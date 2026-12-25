package com.yonn2222.zapp.download

import android.content.Context
import android.content.pm.ServiceInfo
import android.os.Build
import androidx.work.CoroutineWorker
import androidx.work.ForegroundInfo
import androidx.work.WorkInfo
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import com.yonn2222.zapp.BuildConfig
import com.yonn2222.zapp.data.network.retryAfter
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.net.HttpURLConnection
import kotlin.time.Duration.Companion.milliseconds
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import org.koin.core.component.KoinComponent
import org.koin.core.component.inject
import timber.log.Timber

private const val SHOW_ID = "PersistedShowId"
private const val ADDRESS = "SourceUrl"
private const val PATH = "TargetFileUri"
private const val TITLE = "Title"
private const val PROGRESS = "Progress"
private const val SIZE = "Size"
private const val KEPT_PART = "KeptPart"
private const val WAITS_FOR_SPACE = "WaitsForSpace"
private const val ERROR = "Error"
private const val MAY_ASK_AGAIN = "MayAskAgain"
private const val ASKS_FOR_ADDRESS = "AsksForAddress"

private const val MAX_RETRIES = 3
private val TIME_BETWEEN_REPORTS = 500.milliseconds

private const val HTTP_RANGE_NOT_SATISFIABLE = 416

/** Loads one video as file or stream. Goes on where it has stopped if a part of it is there. */
class DownloadWorker(context: Context, parameters: WorkerParameters) :
	CoroutineWorker(context, parameters), KoinComponent {

	companion object {

		/** @param mayAskAgain if the source can be asked for a new address once this one has expired */
		fun createInput(showId: Int, address: String, path: String, title: String, mayAskAgain: Boolean = false) =
			workDataOf(SHOW_ID to showId, ADDRESS to address, PATH to path, TITLE to title, MAY_ASK_AGAIN to mayAskAgain)

		/** @return true if the download goes on with a new address of the source */
		fun asksForAddress(work: WorkInfo): Boolean = work.outputData.getBoolean(ASKS_FOR_ADDRESS, false)

		/** @return between 0 and 100, null if it is not known */
		fun getProgress(work: WorkInfo): Int? = work.progress.getInt(PROGRESS, -1).takeIf { it >= 0 }

		/** @return bytes of the whole video, null if they are not known */
		fun getSize(work: WorkInfo): Long? {
			val data = if (work.state.isFinished) work.outputData else work.progress
			return data.getLong(SIZE, 0).takeIf { it > 0 }
		}

		/** @return true if the download has stopped because the device is full */
		fun isWaitingForSpace(work: WorkInfo): Boolean = work.outputData.getBoolean(WAITS_FOR_SPACE, false)

		/** @return why the download has failed, null if it has not */
		fun getError(work: WorkInfo): DownloadError? {
			return work.outputData.getString(ERROR)?.let(DownloadError::valueOf)
		}

		/** @return true if the loaded part of a failed download is still there, so it can go on later */
		fun hasKeptPart(work: WorkInfo): Boolean = work.outputData.getBoolean(KEPT_PART, false)
	}

	private val httpClient: OkHttpClient by inject()
	private val files: DownloadFiles by inject()
	private val streams: DownloadStreams by inject()
	private val notifications: DownloadNotifications by inject()
	private val conditions: DownloadConditions by inject()

	private val showId = inputData.getInt(SHOW_ID, 0)
	private val title = inputData.getString(TITLE).orEmpty()

	// written while loading, read by the reports
	@Volatile
	private var loadedBytes = 0L

	/** 0 if it is not known. */
	@Volatile
	private var totalBytes = 0L

	@Volatile
	private var percent = 0

	override suspend fun doWork(): Result = withContext(Dispatchers.IO) {
		val address = inputData.getString(ADDRESS)
		val path = inputData.getString(PATH)

		// the job was queued by an older build with downloads
		if (!BuildConfig.DOWNLOADS_ENABLED || address == null || path == null) {
			return@withContext Result.failure()
		}

		val stream = StoredStream.fromPath(path)
		notifications.cancel(showId)

		// the size of a stream is not known before, and nothing may be started on a full device
		if (conditions.lacksSpace(showId, path, 0)) {
			return@withContext waitForSpace()
		}

		try {
			whileReporting {
				if (stream == null) loadFile(address, path) else loadStream(stream)
			}
			notifications.showCompleted(showId, title)
			Result.success(workDataOf(SIZE to loadedBytes))
		} catch (e: DownloadFailedException) {
			retryOrFail(path, e)
		} catch (e: IOException) {
			currentCoroutineContext().ensureActive()
			retryOrFail(path, DownloadFailedException(DownloadError.Connection, e))
		}
	}

	private suspend fun loadStream(stream: StoredStream) {
		streams.load(stream) { contentLength, bytesDownloaded, percentDownloaded ->
			totalBytes = contentLength.coerceAtLeast(0)
			loadedBytes = bytesDownloaded
			percent = percentDownloaded.toInt().coerceIn(0, 100)
		}
	}

	private suspend fun loadFile(address: String, path: String): Unit = coroutineScope {
		val existingBytes = files.size(path)
		loadedBytes = existingBytes
		val request = Request.Builder().url(address)
		if (existingBytes > 0) {
			request.header("Range", "bytes=$existingBytes-")
		}
		val call = httpClient.newCall(request.build())

		// reading blocks, only this ends it at once
		val canceller = launch {
			try {
				awaitCancellation()
			} finally {
				call.cancel()
			}
		}

		val isPartUseless = call.execute().use { response ->
			val isPartTooLong = existingBytes > 0 && response.code == HTTP_RANGE_NOT_SATISFIABLE
			when {
				response.isCompleteWith(existingBytes) -> false
				isPartTooLong -> true
				else -> {
					save(response, path)
					false
				}
			}
		}
		canceller.cancel()

		if (isPartUseless) {
			// the broadcaster has another file now, without the part this happens only once
			orStorageError { files.open(path, append = false).close() }
			loadFile(address, path)
		} else {
			files.publish(path)
		}
	}

	private suspend fun save(response: Response, path: String) {
		if (!response.isSuccessful) {
			val wait = retryAfter(response.header("Retry-After"))
			throw DownloadFailedException(DownloadError.ofHttpStatus(response.code), retryAfter = wait)
		}

		// other servers send the whole file again
		val continues = response.code == HttpURLConnection.HTTP_PARTIAL
		val body = response.body ?: throw IOException("Response has no body.")
		// the page of a hotel Wi-Fi is not the video
		if (body.contentType()?.type == "text") {
			throw DownloadFailedException(DownloadError.Connection)
		}
		if (!continues) {
			loadedBytes = 0
		}
		totalBytes = if (body.contentLength() > 0) loadedBytes + body.contentLength() else 0

		// nothing is written if it does not fit anyway
		if (conditions.lacksSpace(showId, path, body.contentLength().coerceAtLeast(0))) {
			throw DownloadFailedException(DownloadError.Storage)
		}

		val output = orStorageError { files.open(path, append = continues) }
		output.use { body.byteStream().use { input -> copy(input, output) } }
	}

	private suspend fun copy(input: InputStream, output: OutputStream) {
		val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
		var count = input.read(buffer)

		while (count >= 0) {
			currentCoroutineContext().ensureActive()
			orStorageError { output.write(buffer, 0, count) }
			loadedBytes += count
			if (totalBytes > 0) {
				percent = (loadedBytes * 100 / totalBytes).toInt()
			}
			count = input.read(buffer)
		}
	}

	/** Only a bad connection gets better, so only then the loaded part stays. */
	private suspend fun retryOrFail(path: String, exception: DownloadFailedException): Result {
		Timber.w(exception)
		if (conditions.lacksSpace(showId, path, (totalBytes - loadedBytes).coerceAtLeast(0))) {
			return waitForSpace()
		}
		val isConnectionError = exception.error == DownloadError.Connection

		if (isConnectionError && runAttemptCount < MAX_RETRIES) {
			// The wait is part of the work, so a restart of the app asks again earlier
			delay(minimumWait(exception.retryAfter))
			return Result.retry()
		}

		val isAddressExpired = exception.error == DownloadError.Gone || exception.error == DownloadError.Blocked
		if (isAddressExpired && inputData.getBoolean(MAY_ASK_AGAIN, false)) {
			return Result.failure(workDataOf(ASKS_FOR_ADDRESS to true, ERROR to exception.error.name, SIZE to totalBytes))
		}

		if (!isConnectionError) {
			val stream = StoredStream.fromPath(path)
			if (stream == null) files.delete(path) else streams.delete(stream)
		}
		notifications.showFailed(showId, title, exception.error)
		return Result.failure(workDataOf(KEPT_PART to isConnectionError, ERROR to exception.error.name, SIZE to totalBytes))
	}

	/** Ends the work and keeps the part, [DownloadController] starts it again when there is space. */
	private fun waitForSpace(): Result {
		return Result.failure(workDataOf(WAITS_FOR_SPACE to true, SIZE to totalBytes))
	}

	private suspend fun whileReporting(load: suspend () -> Unit) = coroutineScope {
		val reports = launch {
			while (true) {
				report()
				delay(TIME_BETWEEN_REPORTS)
			}
		}
		load()
		reports.cancel()
	}

	private suspend fun report() {
		// a paused download keeps its last progress until the new one is known
		if (percent > 0) {
			setProgress(workDataOf(PROGRESS to percent, SIZE to totalBytes))
		}

		try {
			setForeground(getForegroundInfo())
		} catch (e: CancellationException) {
			throw e
		} catch (e: IllegalStateException) {
			// not allowed for a retry in the background, it then runs without a notification
			Timber.w(e)
		}
	}

	override suspend fun getForegroundInfo(): ForegroundInfo {
		val cancelIntent = WorkManager.getInstance(applicationContext).createCancelPendingIntent(id)
		val notification = notifications.progress(showId, title, percent, loadedBytes, totalBytes, cancelIntent)

		return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
			ForegroundInfo(id.hashCode(), notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC)
		} else {
			ForegroundInfo(id.hashCode(), notification)
		}
	}

	/** A full or removed storage does not get better by trying again. */
	private inline fun <T> orStorageError(action: () -> T): T {
		return try {
			action()
		} catch (e: IOException) {
			throw DownloadFailedException(DownloadError.Storage, e)
		}
	}

	/** The app was stopped after the last byte, so there is nothing left to load. */
	private fun Response.isCompleteWith(existingBytes: Long): Boolean {
		return code == HTTP_RANGE_NOT_SATISFIABLE && header("Content-Range") == "bytes */$existingBytes"
	}
}

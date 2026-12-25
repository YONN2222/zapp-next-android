package com.yonn2222.zapp.download

import android.content.Context
import android.os.Build
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.OutOfQuotaPolicy
import androidx.work.WorkInfo
import androidx.work.WorkManager
import androidx.work.WorkRequest
import androidx.work.await
import com.yonn2222.zapp.data.library.DownloadKind
import com.yonn2222.zapp.data.library.MediathekRepository
import com.yonn2222.zapp.data.library.PersistedMediathekShow
import com.yonn2222.zapp.data.library.Quality
import com.yonn2222.zapp.data.library.toCatalogItem
import com.yonn2222.zapp.data.settings.AppSettings
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import org.joda.time.DateTime

private const val WORK_TAG = "zapp_download"

/** Hands downloads to the system, which runs a [DownloadWorker] for each of them when their network is there. */
class DownloadQueue(
	context: Context,
	private val library: MediathekRepository,
	private val settings: AppSettings,
	private val states: DownloadStates,
	private val notifications: DownloadNotifications
) {

	private val workManager = WorkManager.getInstance(context)

	/** Held while a download and its work are saved one after the other. */
	private val enqueueing = Mutex()

	val works: Flow<List<WorkInfo>>
		get() = workManager.getWorkInfosByTagFlow(WORK_TAG)

	/** Replaces the work a download already has. */
	suspend fun add(
		show: PersistedMediathekShow,
		quality: Quality,
		path: String,
		mayAskAgain: Boolean = true
	) {
		val stream = StoredStream.fromPath(path)
		val address = stream?.address
			?: show.mediathekShow.getVideoUrl(quality)
			?: throw DownloadFailedException(DownloadError.Gone)
		val constraints = Constraints(
			requiredNetworkType = if (settings.downloadsOnlyOnWifi.value.value) {
				NetworkType.UNMETERED
			} else {
				NetworkType.CONNECTED
			},
			// up to Android 7 the library runs work with this constraint in a way that urgent work always fails
			requiresStorageNotLow = Build.VERSION.SDK_INT >= Build.VERSION_CODES.O
		)
		val work = OneTimeWorkRequestBuilder<DownloadWorker>()
			.setExpedited(OutOfQuotaPolicy.RUN_AS_NON_EXPEDITED_WORK_REQUEST)
			.setConstraints(constraints)
			.setInputData(
				DownloadWorker.createInput(
					showId = show.id,
					address = address,
					path = path,
					title = show.mediathekShow.title,
					// addresses of the classic search do not expire
					mayAskAgain = mayAskAgain && show.mediathekShow.toCatalogItem() != null
				)
			)
			.setBackoffCriteria(BackoffPolicy.LINEAR, WorkRequest.MIN_BACKOFF_MILLIS, TimeUnit.MILLISECONDS)
			.addTag(show.id.toString())
			.addTag(WORK_TAG)
			.build()

		val status = states.waitingStatus(show.id, path, show.missingDownloadBytes)
		val record = show.downloadRecord.copy(
			downloadId = work.id.hashCode(),
			downloadedAt = DateTime.now(),
			downloadedVideoPath = path,
			downloadStatus = status,
			downloadError = null,
			downloadKind = if (stream == null) DownloadKind.File else DownloadKind.Stream,
			downloadQuality = quality
		)
		notifications.showWaiting(show.id, show.mediathekShow.title, status)
		enqueueing.withLock {
			library.saveDownload(record)
			workManager.enqueueUniqueWork("download_${show.id}", ExistingWorkPolicy.REPLACE, work).await()
		}
	}

	suspend fun hasLost(showId: Int): Boolean = enqueueing.withLock {
		val downloadId = library.getPersistedShow(showId).first().downloadId
		workManager.getWorkInfosByTagFlow(showId.toString()).first().none { it.id.hashCode() == downloadId }
	}

	suspend fun cancel(showId: Int) {
		workManager.cancelAllWorkByTag(showId.toString()).await()
		notifications.cancel(showId)
	}

	fun cancelAll() {
		workManager.cancelAllWorkByTag(WORK_TAG)
	}
}

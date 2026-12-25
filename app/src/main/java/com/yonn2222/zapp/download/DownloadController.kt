package com.yonn2222.zapp.download

import android.content.Context
import androidx.work.WorkInfo
import com.yonn2222.zapp.BuildConfig
import com.yonn2222.zapp.data.catalog.united.UnitedCatalog
import com.yonn2222.zapp.data.library.DownloadKind
import com.yonn2222.zapp.data.library.DownloadRecord
import com.yonn2222.zapp.data.library.DownloadStatus
import com.yonn2222.zapp.data.library.MediathekRepository
import com.yonn2222.zapp.data.library.MediathekShow
import com.yonn2222.zapp.data.library.PersistedMediathekShow
import com.yonn2222.zapp.data.library.Quality
import com.yonn2222.zapp.data.library.toCatalogItem
import com.yonn2222.zapp.data.settings.AppSettings
import java.io.IOException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import timber.log.Timber

/**
 * Starts, pauses and deletes downloads. [DownloadWorker] loads the files, its state is copied into
 * the library, which is what the app shows.
 */
class DownloadController(
	context: Context,
	private val scope: CoroutineScope,
	private val library: MediathekRepository,
	private val unitedCatalog: UnitedCatalog,
	private val settings: AppSettings,
	private val files: DownloadFiles,
	private val streams: DownloadStreams,
	private val notifications: DownloadNotifications,
	private val conditions: DownloadConditions,
	private val covers: DownloadCovers
) {

	private val states = DownloadStates(library, settings, files, streams, conditions, notifications)
	private val queue = DownloadQueue(context, library, settings, states, notifications)

	/** Pages can ask for the same at the same time, a download must only be started once. */
	private val goingOn = Mutex()

	/** Call once when the app starts. */
	fun startUp() {
		if (BuildConfig.DOWNLOADS_ENABLED) {
			notifications.createChannels()
		} else {
			removeLeftoversOfOtherBuilds()
		}

		scope.launch(Dispatchers.IO) {
			states.checkFiles()
			keepCovers()
			if (BuildConfig.DOWNLOADS_ENABLED) {
				restoreLostWork()
				goOnWithSpace()
			}
			// what a download waits for can change while its work stays the same
			val changes = conditions.networkChanges.onStart { emit(Unit) }
			combine(queue.works, changes) { works, _ -> works }
				.collect { works -> works.forEach { saveState(it) } }
		}
		scope.launch(Dispatchers.IO) {
			settings.downloadsOnlyOnWifi.value.drop(1).collect { useOtherNetwork() }
		}
	}

	/**
	 * Replaces an older download of the same show. If another profile has the video already or loads
	 * it right now, this one only joins. A download the other one has paused goes on for both.
	 *
	 * @param showId of a show whose addresses have just been loaded
	 */
	suspend fun start(showId: Int, quality: Quality) = withContext(Dispatchers.IO) {
		check(BuildConfig.DOWNLOADS_ENABLED) { "Downloads are not part of this build." }

		states.checkFiles()
		val oldShow = library.getPersistedShow(showId).first()
		val isUsedByOthers = !library.removeDownload(showId)

		library.addDownload(showId)
		try {
			when (oldShow.downloadStatus.takeIf { isUsedByOthers }) {
				DownloadStatus.COMPLETED, DownloadStatus.QUEUED, DownloadStatus.DOWNLOADING,
				DownloadStatus.WAITING_FOR_WIFI, DownloadStatus.WAITING_FOR_INTERNET,
				DownloadStatus.WAITING_FOR_SPACE -> Unit
				DownloadStatus.PAUSED -> resume(showId)
				else -> loadFromTheBeginning(showId, quality)
			}
		} catch (e: Exception) {
			// nothing has started, so nobody has a download that could be joined
			if (oldShow.downloadStatus == DownloadStatus.NONE) library.removeDownload(showId)
			throw e
		}
	}

	private suspend fun loadFromTheBeginning(showId: Int, quality: Quality, mayAskAgain: Boolean = true) {
		val oldShow = library.getPersistedShow(showId).first()
		val video = oldShow.mediathekShow
		// this can fail without internet, so nothing is removed before
		val stream = video.streamToStore
			?.takeIf { video.downloadKind == DownloadKind.Stream }
			?.let { address -> streams.choose(address, quality) }
		if (!isStillWanted(oldShow)) return

		removeFile(oldShow)
		try {
			val path = stream?.path ?: files.create(video, quality)
			queue.add(library.getPersistedShow(showId).first(), quality, path, mayAskAgain)
		} catch (e: CancellationException) {
			throw e
		} catch (e: Exception) {
			// what was in the list stays there, "try again" works
			if (oldShow.downloadStatus != DownloadStatus.NONE) saveFailure(oldShow, e)
			throw e
		}
	}

	/** Keeps the part that is already loaded. */
	suspend fun pause(showId: Int) = withContext(Dispatchers.IO) {
		val show = library.getPersistedShow(showId).first()

		if (show.downloadStatus.isUnfinished) {
			// without its id the end of the work does not count as cancelled by the user
			library.saveDownload(
				show.downloadRecord.copy(downloadId = 0, downloadStatus = DownloadStatus.PAUSED)
			)
			queue.cancel(showId)
			// another one may have waited for the space
			goOnWithSpace()
		}
	}

	/** Goes on with a paused or failed download, or loads a missing file again. */
	suspend fun resume(showId: Int, mayAskAgain: Boolean = true) = withContext(Dispatchers.IO) {
		val show = library.getPersistedShow(showId).first()
		val oldQuality = show.downloadQuality
		val oldAddress = oldQuality?.let { show.mediathekShow.getVideoUrl(it) }
		val path = show.downloadedVideoPath

		val newShow = loadWithNewAddresses(show.mediathekShow)
		if (!isStillWanted(show)) return@withContext
		val qualities = newShow.supportedDownloadQualities
		val quality = oldQuality?.takeIf { it in qualities }
			?: qualities.lastOrNull()
			?: throw DownloadFailedException(DownloadError.Gone)

		// what is left of a missing file is not worth keeping
		val canGoOn = if (path == null || show.downloadStatus == DownloadStatus.FILE_MISSING) {
			false
		} else if (newShow.downloadKind == DownloadKind.Stream) {
			StoredStream.fromPath(path)?.address == newShow.streamToStore
		} else {
			oldAddress?.withoutQuery() == newShow.getVideoUrl(quality)?.withoutQuery() && files.size(path) > 0
		}

		if (path != null && canGoOn) {
			queue.add(library.getPersistedShow(showId).first(), quality, path, mayAskAgain)
		} else {
			loadFromTheBeginning(showId, quality, mayAskAgain)
		}
	}

	/** Cancels a running download or deletes a finished one, unless another profile still needs it. */
	suspend fun delete(showId: Int) = withContext(Dispatchers.IO) {
		if (library.removeDownload(showId)) {
			removeFile(library.getPersistedShow(showId).first())
			// another one may have waited for the space
			goOnWithSpace()
		}
	}

	/** Deletes everything a profile has loaded, except for what another one still needs. */
	suspend fun deleteAllOf(profileId: String) = withContext(Dispatchers.IO) {
		library.getDownloadIds(profileId)
			.filter { library.removeDownload(it, profileId) }
			.forEach { removeFile(library.getPersistedShow(it).first()) }
	}

	/** Downloads whose files have been deleted say so afterwards. */
	suspend fun checkFiles() = withContext(Dispatchers.IO) {
		states.checkFiles()
	}

	/** Call when downloads become visible: files can be gone and space can be free again. */
	suspend fun refresh() = withContext(Dispatchers.IO) {
		states.checkFiles()
		keepCovers()
		if (BuildConfig.DOWNLOADS_ENABLED) {
			goOnWithSpace()
		}
	}

	/** Not awaited, pictures can take long. */
	private fun keepCovers() {
		scope.launch(Dispatchers.IO) {
			library.getFinishedDownloads()
				.map { library.getPersistedShow(it).first() }
				.forEach { covers.keep(it.id, it.mediathekShow.imageUrl) }
		}
	}

	/** A download without its work would load forever, for example after its data was restored. */
	private suspend fun restoreLostWork() {
		unfinishedShows()
			.filter { queue.hasLost(it.id) }
			.forEach { startAgain(it) }
	}

	private suspend fun goOnWithSpace() = goingOn.withLock {
		unfinishedShows()
			.filter { it.downloadStatus == DownloadStatus.WAITING_FOR_SPACE && !states.lacksSpaceFor(it) }
			.forEach { startAgain(it) }
	}

	/** @return false if the user has paused or deleted the download while the app asked a server */
	private suspend fun isStillWanted(show: PersistedMediathekShow): Boolean {
		val record = library.getPersistedShow(show.id).first().downloadRecord
		return record == show.downloadRecord && library.isDownloadUsed(show.id)
	}

	private suspend fun startAgain(show: PersistedMediathekShow) {
		val quality = show.downloadQuality
		val path = show.downloadedVideoPath
		if (quality == null || path == null) {
			// of an older version, "try again" loads it anew
			library.saveDownload(show.downloadRecord.copy(downloadStatus = DownloadStatus.FAILED))
			return
		}

		try {
			queue.add(show, quality, path)
		} catch (e: CancellationException) {
			throw e
		} catch (e: Exception) {
			Timber.w(e)
			saveFailure(show, e)
		}
	}

	private suspend fun saveFailure(show: PersistedMediathekShow, exception: Exception) {
		val error = (exception as? DownloadFailedException)?.error ?: DownloadError.Storage
		library.saveDownload(
			DownloadRecord(show.id, downloadStatus = DownloadStatus.FAILED, downloadError = error, downloadQuality = show.downloadQuality)
		)
	}

	private suspend fun unfinishedShows(): List<PersistedMediathekShow> {
		return library.getUnfinishedDownloads()
			.map { library.getPersistedShow(it).first() }
			.filter { it.downloadStatus.isUnfinished }
	}

	private suspend fun loadWithNewAddresses(show: MediathekShow): MediathekShow {
		// addresses of the classic search do not expire
		val item = show.toCatalogItem() ?: return show
		return try {
			library.persistOrUpdateShow(unitedCatalog.loadBest(listOf(item))).first().mediathekShow
		} catch (e: IOException) {
			// without internet the download waits with the address it has
			Timber.i(e)
			show
		}
	}

	/** The network a download waits for is part of its work, so running and waiting ones need a new one. */
	private suspend fun useOtherNetwork() {
		unfinishedShows().forEach { startAgain(it) }
	}

	private suspend fun removeForAll(show: PersistedMediathekShow) {
		library.removeDownloadForAll(show.id)
		removeFile(show)
	}

	private suspend fun removeFile(show: PersistedMediathekShow) {
		library.saveDownload(DownloadRecord(show.id))
		queue.cancel(show.id)
		covers.delete(show.id)
		val path = show.downloadedVideoPath ?: return
		val stream = StoredStream.fromPath(path)
		if (stream == null) files.delete(path) else streams.delete(stream)
	}

	private suspend fun saveState(work: WorkInfo) {
		val show = library.getPersistedShowByDownloadId(work.id.hashCode()).first() ?: return
		// old work reports again and again, it must not undo what has happened to a finished download
		if (!show.downloadStatus.isUnfinished) return

		// by the button of its notification
		if (work.state == WorkInfo.State.CANCELLED) {
			removeForAll(show)
		} else if (DownloadWorker.asksForAddress(work)) {
			loadWithNewAddress(show, work)
		} else {
			states.save(work, show)
			if (work.state == WorkInfo.State.SUCCEEDED) {
				keepCovers()
			}
			// what it did not need is free for one that waits
			if (work.state.isFinished && !DownloadWorker.isWaitingForSpace(work)) {
				goOnWithSpace()
			}
		}
	}

	/** The broadcaster did not know the address any more, so the source is asked once. */
	private suspend fun loadWithNewAddress(show: PersistedMediathekShow, work: WorkInfo) {
		try {
			resume(show.id, mayAskAgain = false)
		} catch (e: CancellationException) {
			throw e
		} catch (e: Exception) {
			Timber.w(e)
			if (!isStillWanted(show)) return
			val error = DownloadWorker.getError(work) ?: DownloadError.Gone
			library.saveDownload(
				show.downloadRecord.copy(downloadStatus = DownloadStatus.FAILED, downloadError = error)
			)
			notifications.showFailed(show.id, show.mediathekShow.title, error)
		}
	}

	private fun removeLeftoversOfOtherBuilds() {
		queue.cancelAll()
		scope.launch(Dispatchers.IO) {
			library.getUnfinishedDownloads().forEach { removeForAll(library.getPersistedShow(it).first()) }
		}
	}

	/** Tokens in the query change, the file stays the same. */
	private fun String.withoutQuery() = substringBefore('?')
}

package com.yonn2222.zapp.download

import androidx.work.WorkInfo
import com.yonn2222.zapp.data.library.DownloadStatus
import com.yonn2222.zapp.data.library.MediathekRepository
import com.yonn2222.zapp.data.library.PersistedMediathekShow
import com.yonn2222.zapp.data.settings.AppSettings
import kotlinx.coroutines.flow.first

/** Keeps the state of every download in the library true. It is what the whole app shows. */
class DownloadStates(
	private val library: MediathekRepository,
	private val settings: AppSettings,
	private val files: DownloadFiles,
	private val streams: DownloadStreams,
	private val conditions: DownloadConditions,
	private val notifications: DownloadNotifications
) {

	private val onlyOnWifi: Boolean
		get() = settings.downloadsOnlyOnWifi.value.value

	/** @return why the download does not run yet, [DownloadStatus.QUEUED] if nothing is in its way */
	suspend fun waitingStatus(showId: Int, path: String, missingBytes: Long): DownloadStatus {
		return conditions.waitingStatus(showId, path, missingBytes, onlyOnWifi)
	}

	suspend fun lacksSpaceFor(show: PersistedMediathekShow): Boolean {
		val path = show.downloadedVideoPath ?: return false
		return conditions.lacksSpace(show.id, path, show.missingDownloadBytes)
	}

	/** Copies what the work of a running or waiting download says. */
	suspend fun save(work: WorkInfo, show: PersistedMediathekShow) {
		val path = show.downloadedVideoPath
		val isWaitingForSpace = DownloadWorker.isWaitingForSpace(work)
		val size = DownloadWorker.getSize(work) ?: show.downloadSize
		val progress = DownloadWorker.getProgress(work) ?: show.downloadProgress

		val status = when (work.state) {
			WorkInfo.State.SUCCEEDED -> DownloadStatus.COMPLETED
			WorkInfo.State.RUNNING -> DownloadStatus.DOWNLOADING
			WorkInfo.State.FAILED -> if (isWaitingForSpace) DownloadStatus.WAITING_FOR_SPACE else DownloadStatus.FAILED
			else -> waitingStatus(show.id, path.orEmpty(), size - size * progress / 100)
		}

		library.updateDownloadState(
			downloadId = show.downloadId,
			status = status,
			progress = progress,
			size = size,
			error = DownloadWorker.getError(work)
		)

		if (status == DownloadStatus.FAILED && !DownloadWorker.hasKeptPart(work)) {
			// another download can get a file with the same name now
			library.forgetDownloadPath(show.downloadId)
		}

		if (status != show.downloadStatus && status.isWaiting) {
			notifications.showWaiting(show.id, show.mediathekShow.title, status)
		}
	}

	/**
	 * A finished download whose file the user or the system has deleted says so, and is done again
	 * if the file comes back. One on a removed SD card stays as it is.
	 */
	suspend fun checkFiles() {
		library.getFinishedDownloads()
			.map { library.getPersistedShow(it).first() }
			.forEach { checkFile(it) }
	}

	private suspend fun checkFile(show: PersistedMediathekShow) {
		val path = show.downloadedVideoPath ?: return
		val stream = StoredStream.fromPath(path)
		val status = if (show.downloadStatus == DownloadStatus.COMPLETED) {
			val isMissing = stream?.let(streams::isDeleted) ?: files.isMissing(path, show.downloadSize)
			if (isMissing) DownloadStatus.FILE_MISSING else return
		} else {
			val isBack = stream?.let { !streams.isDeleted(it) } ?: files.isComplete(path, show.downloadSize)
			if (isBack) DownloadStatus.COMPLETED else return
		}

		library.saveDownload(show.downloadRecord.copy(downloadStatus = status))
		// "download complete" is not true any more
		notifications.cancel(show.id)
	}
}

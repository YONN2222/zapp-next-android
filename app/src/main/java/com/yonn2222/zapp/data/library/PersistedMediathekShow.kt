package com.yonn2222.zapp.data.library

import androidx.room.Embedded
import com.yonn2222.zapp.download.DownloadError

/** A [StoredShow] together with the [ProfileShow] of the active profile. */
data class PersistedMediathekShow(

	@Embedded
	val downloadRecord: DownloadRecord = DownloadRecord(id = 0),

	val playbackPosition: Long = 0,
	val videoDuration: Long = 0,

	@Embedded
	val mediathekShow: MediathekShow
) {
	val id: Int
		get() = downloadRecord.id

	val downloadId: Int
		get() = downloadRecord.downloadId

	val downloadedVideoPath: String?
		get() = downloadRecord.downloadedVideoPath

	val downloadStatus: DownloadStatus
		get() = downloadRecord.downloadStatus

	val downloadProgress: Int
		get() = downloadRecord.downloadProgress

	val downloadQuality: Quality?
		get() = downloadRecord.downloadQuality

	val downloadSize: Long
		get() = downloadRecord.downloadSize

	val downloadError: DownloadError?
		get() = downloadRecord.downloadError

	/** What is still to be loaded, 0 if the size is unknown. */
	val missingDownloadBytes: Long
		get() = downloadSize - downloadSize * downloadProgress / 100

	/** Between 0 and 1, 0 if the length is unknown. */
	val progress: Float
		get() = if (videoDuration > 0) playbackPosition.toFloat() / videoDuration else 0f

	/** The last minutes are usually credits. */
	val isFinished: Boolean
		get() = progress >= 0.95f

	/** Null while the download is still running, its file is not playable then. */
	val downloadedFile: String?
		get() = downloadedVideoPath.takeIf { downloadStatus == DownloadStatus.COMPLETED }

	val remainingMinutes: Int
		get() = ((videoDuration - playbackPosition) / 60_000).toInt().coerceAtLeast(1)
}

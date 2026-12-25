package com.yonn2222.zapp.data.library

import com.yonn2222.zapp.download.DownloadError
import org.joda.time.DateTime

/**
 * Everything about the download of a [StoredShow]. It is written on its own, so saving it never
 * touches the show. The defaults mean that there is no download.
 */
data class DownloadRecord(

	/** Of the show. */
	val id: Int,

	/** Of the work that loads it, 0 if there is none. */
	val downloadId: Int = 0,
	val downloadedAt: DateTime? = null,
	val downloadedVideoPath: String? = null,
	val downloadStatus: DownloadStatus = DownloadStatus.NONE,
	val downloadProgress: Int = 0,
	val downloadKind: DownloadKind = DownloadKind.File,

	/** Unknown for downloads of older versions. */
	val downloadQuality: Quality? = null,

	/** Bytes of the whole video, 0 if it is unknown. */
	val downloadSize: Long = 0,

	/** Why it has failed. */
	val downloadError: DownloadError? = null
)

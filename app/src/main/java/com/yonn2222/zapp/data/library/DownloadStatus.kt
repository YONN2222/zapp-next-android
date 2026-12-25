package com.yonn2222.zapp.data.library

/** The database stores the position, so new ones only come at the end. */
enum class DownloadStatus {
	NONE,
	QUEUED,
	DOWNLOADING,
	PAUSED,
	COMPLETED,
	CANCELLED,
	FAILED,
	REMOVED,
	DELETED,
	ADDED,
	WAITING_FOR_WIFI,
	WAITING_FOR_INTERNET,
	WAITING_FOR_SPACE,

	/** It was complete, but the file has been deleted outside of the app. */
	FILE_MISSING;

	val isWaiting: Boolean
		get() = this == QUEUED || this == WAITING_FOR_WIFI || this == WAITING_FOR_INTERNET || this == WAITING_FOR_SPACE

	/** Loads or will go on by itself. */
	val isUnfinished: Boolean
		get() = isWaiting || this == DOWNLOADING
}

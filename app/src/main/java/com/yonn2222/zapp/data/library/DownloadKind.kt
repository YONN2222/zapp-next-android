package com.yonn2222.zapp.data.library

/** How a downloaded video is stored. */
enum class DownloadKind {

	/** One video file that other apps can see too. */
	File,

	/** Parts of an adaptive stream, only playable inside this app. */
	Stream
}

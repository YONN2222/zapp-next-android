package com.yonn2222.zapp.player

import java.io.Serializable

/**
 * Subtitle file that is not part of the video itself.
 */
data class VideoSubtitle(
	val url: String,
	val language: String,
	val label: String? = null
) : Serializable

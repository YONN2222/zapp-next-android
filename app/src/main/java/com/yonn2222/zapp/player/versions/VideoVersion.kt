package com.yonn2222.zapp.player.versions

import com.yonn2222.zapp.player.VideoInfo
import com.yonn2222.zapp.player.VideoSubtitle

/**
 * One version of a show, e.g. the english one or the one with audio description.
 * Each version has its own video files.
 *
 * @param audioLanguage audio track to start with, if the video contains more than one
 * @param subtitleLanguage subtitles to start with, null for no subtitles
 */
data class VideoVersion(
	val label: String,
	val url: String,
	val urlLowestQuality: String? = null,
	val urlHighestQuality: String? = null,
	val subtitles: List<VideoSubtitle> = emptyList(),
	val audioLanguage: String? = null,
	val subtitleLanguage: String? = null,
	val isOriginal: Boolean = false
)

/** @param allSubtitles used if the video has none on its own */
fun VideoInfo.toVersion(label: String, allSubtitles: List<VideoSubtitle>): VideoVersion {
	return VideoVersion(
		label = label,
		url = url,
		urlLowestQuality = urlLowestQuality,
		urlHighestQuality = urlHighestQuality,
		subtitles = subtitles.ifEmpty { allSubtitles }
	)
}

/**
 * @param selectable versions the user can switch between, empty if
 * all languages are part of the current video
 * @param current version to play now
 */
data class VideoVersions(
	val selectable: List<VideoVersion>,
	val current: VideoVersion?
)

package com.yonn2222.zapp.player.versions

import android.content.Context
import com.yonn2222.zapp.R
import com.yonn2222.zapp.data.library.MediathekShow
import com.yonn2222.zapp.data.library.Quality
import com.yonn2222.zapp.player.VideoInfo

/** Addition to the title of a version, for example "(Englisch)". */
val TITLE_SUFFIX = "( –)? \\([^()]*\\)$".toRegex()

private val ORIGINAL_LABEL = "original|englisch|\\bOV\\b|\\bOmU\\b".toRegex(RegexOption.IGNORE_CASE)

/**
 * MediathekView lists each version as a separate show. They only differ in a suffix, e.g.
 * "Magic Mike" and "Magic Mike (Englisch)".
 *
 * @param shows search results for the title of the video
 */
fun findMediathekVersions(context: Context, shows: List<MediathekShow>, video: VideoInfo): VideoVersions? {
	// the addresses of the catalog can differ from those of MediathekView
	val currentShow = shows.find { video.isSameVersion(it.videoUrl) }
		?: shows.find { it.title == video.title }
	val duration = currentShow?.duration

	// some channels use the same website for each version, others at least have the same duration
	val relatedShows = shows.filter {
		it.websiteUrl == video.websiteUrl || (duration != null && it.duration == duration)
	}

	val standardTitle = relatedShows
		.map { it.title }
		.filter { video.title.startsWith(it) }
		.minByOrNull { it.length }
		?: return null

	val versionShows = relatedShows
		.filter {
			it.title.startsWith(standardTitle) &&
				it.title.removePrefix(standardTitle).replace(TITLE_SUFFIX, "").isEmpty()
		}
		.distinctBy { it.title }
		.sortedBy { it.title.length }

	var current: VideoVersion? = null
	val versions = versionShows.map { show ->
		val label = label(context, titleSuffix = show.title.removePrefix(standardTitle))

		// often only the standard version has subtitles, they also fit to versions of the same length
		val subtitles = (listOf(show) + versionShows)
			.find { it.hasSubtitle && it.duration == show.duration }
			?.let(VideoInfo::getSubtitles)
			.orEmpty()

		if (show == currentShow) {
			video.toVersion(label, subtitles).also { current = it }
		} else {
			VideoVersion(
				label = label,
				url = show.videoUrl,
				urlLowestQuality = show.getVideoUrl(Quality.Low),
				urlHighestQuality = show.getVideoUrl(Quality.High),
				subtitles = subtitles,
				isOriginal = ORIGINAL_LABEL.containsMatchIn(label)
			)
		}
	}

	return VideoVersions(versions, current)
}

private fun label(context: Context, titleSuffix: String): String {
	return when (val label = titleSuffix.trim(' ', '–', '(', ')')) {
		"" -> context.getString(R.string.player_version_standard)
		"AD" -> context.getString(R.string.player_version_audio_description)
		else -> label
	}
}

package com.yonn2222.zapp.player.versions

import android.content.Context
import androidx.media3.common.util.Util
import com.yonn2222.zapp.R
import com.yonn2222.zapp.player.VideoInfo
import com.yonn2222.zapp.player.VideoSubtitle
import com.yonn2222.zapp.player.versions.api.ArdAudio
import com.yonn2222.zapp.player.versions.api.ArdFile
import com.yonn2222.zapp.player.versions.api.ArdMedia
import com.yonn2222.zapp.player.versions.api.ArdSubtitle
import java.util.Locale

/** What the files of one version have in common. */
private data class ArdVersionKind(val language: String, val details: List<Int>) {

	val isOriginal = language != VideoInfo.LANGUAGE_GERMAN && details.isEmpty()

	fun label(context: Context): String {
		val languageName = languageName(context, language)

		return if (details.isEmpty()) {
			languageName
		} else {
			"$languageName (${details.joinToString { context.getString(it) }})"
		}
	}
}

/** ARD has separate video files for each version. */
fun findArdVersions(context: Context, media: ArdMedia, video: VideoInfo): VideoVersions {
	val subtitles = media.subtitles.orEmpty().mapNotNull { toVideoSubtitle(context, it) }

	val filesByKind = media.streams.orEmpty()
		.flatMap { stream -> stream.media.orEmpty().map { file -> stream.kind to file } }
		.filter { (_, file) -> file.mimeType == "video/mp4" }
		.groupBy(
			{ (streamKind, file) -> toVersionKind(streamKind, file.audios?.firstOrNull()) },
			{ (_, file) -> file }
		)

	var current: VideoVersion? = null
	val versions = filesByKind.map { (kind, files) ->
		if (files.any { video.isSameVersion(it.url) }) {
			// this only starts in another language if there is no german one
			val isForeign = kind.language != VideoInfo.LANGUAGE_GERMAN

			video.toVersion(kind.label(context), subtitles)
				.copy(
					subtitleLanguage = if (isForeign) VideoInfo.LANGUAGE_GERMAN else null,
					isOriginal = kind.isOriginal
				)
				.also { current = it }
		} else {
			toVideoVersion(kind.label(context), files, subtitles).copy(isOriginal = kind.isOriginal)
		}
	}

	return VideoVersions(versions.sortedBy { it.label }, current)
}

private fun toVersionKind(streamKind: String?, audio: ArdAudio?) = ArdVersionKind(
	language = audio?.languageCode ?: VideoInfo.LANGUAGE_GERMAN,
	details = listOfNotNull(
		if (streamKind == "sign-language") R.string.player_version_sign_language else null,
		when (audio?.kind) {
			"audio-description" -> R.string.player_version_audio_description
			"speech-optimized" -> R.string.player_version_clear_speech
			else -> null
		}
	)
)

private fun toVideoVersion(label: String, files: List<ArdFile>, subtitles: List<VideoSubtitle>): VideoVersion {
	val sortedFiles = files.sortedBy { it.maxVResolutionPx }

	return VideoVersion(
		label = label,
		// same resolutions as MediathekView uses
		url = (sortedFiles.findLast { it.maxVResolutionPx <= 720 } ?: sortedFiles.first()).url,
		urlLowestQuality = (sortedFiles.find { it.maxVResolutionPx >= 360 } ?: sortedFiles.first()).url,
		urlHighestQuality = sortedFiles.last().url,
		subtitles = subtitles
	)
}

private fun toVideoSubtitle(context: Context, subtitle: ArdSubtitle): VideoSubtitle? {
	val source = subtitle.sources?.find { it.kind == "ebutt" }
		?: subtitle.sources?.firstOrNull()
		?: return null

	val languageCode = subtitle.languageCode ?: VideoInfo.LANGUAGE_GERMAN
	val languageName = languageName(context, languageCode)
	val label = when (subtitle.kind) {
		"closed-captions" -> "$languageName (${context.getString(R.string.player_version_closed_captions)})"
		else -> languageName
	}

	return VideoSubtitle(source.url, languageCode, label)
}

private fun languageName(context: Context, languageCode: String): String {
	return if (languageCode == "ov") {
		context.getString(R.string.player_version_original)
	} else {
		Locale.forLanguageTag(Util.normalizeLanguageCode(languageCode)).displayLanguage
	}
}

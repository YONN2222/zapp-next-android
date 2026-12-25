package com.yonn2222.zapp.player.versions.api

import androidx.annotation.Keep

@Keep
data class ArdShow(val widgets: List<ArdWidget>?)

@Keep
data class ArdWidget(val mediaCollection: ArdMediaCollection?)

@Keep
data class ArdMediaCollection(val embedded: ArdMedia?)

@Keep
data class ArdMedia(val streams: List<ArdStream>?, val subtitles: List<ArdSubtitle>?)

/**
 * @param kind "main" or "sign-language"
 */
@Keep
data class ArdStream(val kind: String?, val media: List<ArdFile>?)

@Keep
data class ArdFile(
	val url: String,
	val mimeType: String?,
	val maxVResolutionPx: Int,
	val audios: List<ArdAudio>?
)

/**
 * @param kind "standard", "audio-description" or "speech-optimized"
 * @param languageCode three letter code or "ov" for an unspecified original version
 */
@Keep
data class ArdAudio(val kind: String?, val languageCode: String?)

/**
 * @param kind "normal" or "closed-captions"
 */
@Keep
data class ArdSubtitle(
	val kind: String?,
	val languageCode: String?,
	val sources: List<ArdSubtitleSource>?
)

/**
 * @param kind "ebutt" or "webvtt"
 */
@Keep
data class ArdSubtitleSource(val kind: String?, val url: String)

package com.yonn2222.zapp.player.versions.api

import androidx.annotation.Keep

@Keep
data class ArteShow(val data: ArteData?)

@Keep
data class ArteData(val attributes: ArteAttributes?)

@Keep
data class ArteAttributes(val streams: List<ArteStream>?)

/**
 * @param url hls stream that contains all audio and subtitle languages
 */
@Keep
data class ArteStream(val url: String, val versions: List<ArteVersion>?)

/**
 * @param code e.g. "VOF-STA", this is also part of the stream urls MediathekView knows
 * @param audioLanguage two letter code, "und" or empty
 * @param subtitleLanguage two letter code, "und" or empty
 */
@Keep
data class ArteVersion(
	val code: String?,
	val audioLanguage: String?,
	val subtitleLanguage: String?
)

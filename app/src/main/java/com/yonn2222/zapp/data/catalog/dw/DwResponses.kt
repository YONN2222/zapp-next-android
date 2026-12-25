package com.yonn2222.zapp.data.catalog.dw

import androidx.annotation.Keep

/* Parts of the DW answers. Gson ignores Kotlin's null checks, so everything is nullable. */

@Keep
data class DwList(val items: List<DwTeaser>?)

@Keep
data class DwTeaser(
	val type: String?,
	val name: String?,
	val teaserText: String?,
	val displayDate: String?,
	val duration: Int?,
	val image: DwImage?,
	val reference: DwReference?
)

@Keep
data class DwReference(val id: String?)

@Keep
data class DwImage(val sizes: List<DwImageSize>?)

@Keep
data class DwImageSize(val width: Int?, val url: String?)

@Keep
data class DwDetail(
	val name: String?,
	val teaser: String?,
	val categoryName: String?,
	val permaLink: String?,
	val displayDate: String?,
	val mainContent: DwContent?
)

@Keep
data class DwContent(val duration: Int?, val sources: List<DwMedia>?)

/**
 * @param format "mp4" or "HLS"
 * @param quality size of a file, for example "avc_1280x720"
 */
@Keep
data class DwMedia(val format: String?, val url: String?, val quality: String?)

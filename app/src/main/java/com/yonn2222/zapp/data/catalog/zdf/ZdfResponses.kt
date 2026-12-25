package com.yonn2222.zapp.data.catalog.zdf

import androidx.annotation.Keep
import com.google.gson.annotations.SerializedName

/* Parts of the ZDF answers. Gson ignores Kotlin's null checks, so everything is nullable. */

@Keep
data class ZdfNodes<T>(val nodes: List<T?>?)

@Keep
data class ZdfHome(val modules: ZdfNodes<ZdfModule>?)

@Keep
data class ZdfModule(
	@SerializedName("__typename") val typeName: String?,
	val id: String?,
	val title: String?,
	val items: ZdfNodes<ZdfTeaser>?
)

@Keep
data class ZdfCategory(
	val tabs: List<ZdfTab?>?,
	val pageInfo: ZdfPageInfo?,
	val smartCollections: List<ZdfTeaser?>?
)

@Keep
data class ZdfTab(val id: String?, val label: String?)

@Keep
data class ZdfSearch(val pageInfo: ZdfPageInfo?, val results: List<ZdfSearchResult?>?)

@Keep
data class ZdfSearchResult(val item: ZdfTeaser?)

/** A video or a collection like a series or a film. */
@Keep
data class ZdfTeaser(
	@SerializedName("__typename") val typeName: String?,
	val canonical: String?,
	val title: String?,
	val teaser: ZdfTeaserText?,
	val contentOwner: ZdfTitle?,

	/** Only for films. */
	val video: ZdfVideo?,

	/** Only for series. */
	val countSeasons: Int?,

	// the following only for videos
	val editorialDate: String?,
	val contentType: String?,
	val currentMediaType: String?,
	val episodeInfo: ZdfEpisodeInfo?,
	val smartCollection: ZdfTitle?,
	val availability: ZdfAvailability?,
	val currentMedia: ZdfNodes<ZdfMedia>?,
	val sharingUrl: String?
)

/** Videos have the same fields as teasers, only the type name is missing in most queries. */
typealias ZdfVideo = ZdfTeaser

@Keep
data class ZdfTitle(val title: String?)

@Keep
data class ZdfTeaserText(val title: String?, val description: String?, val imageWithoutLogo: ZdfImage?)

@Keep
data class ZdfImage(val layouts: ZdfImageLayouts?)

@Keep
data class ZdfImageLayouts(
	val dim384X216: String?,
	val dim768X432: String?,
	val dim1280X720: String?,
	val dim1920X1080: String?
)

@Keep
data class ZdfEpisodeInfo(val episodeNumber: Int?)

@Keep
data class ZdfAvailability(val fskBlocked: Boolean?, val vod: ZdfVodAvailability?)

@Keep
data class ZdfVodAvailability(val visibleTo: String?, val fsk: String?)

@Keep
data class ZdfMedia(
	val ptmdTemplate: String?,
	val vodMediaType: String?,
	val duration: Int?,
	val geoLocation: String?,
	val tvService: String?
)

@Keep
data class ZdfSeries(
	val teaser: ZdfTeaserText?,
	val seasonList: ZdfNodes<ZdfSeason>?,
	val seasons: ZdfNodes<ZdfSeason>?
)

@Keep
data class ZdfSeason(val number: Int?, val title: String?, val episodes: ZdfEpisodes?)

@Keep
data class ZdfEpisodes(val pageInfo: ZdfPageInfo?, val nodes: List<ZdfVideo?>?)

@Keep
data class ZdfPageInfo(val hasNextPage: Boolean?, val endCursor: String?)

@Keep
data class ZdfPtmd(
	val attributes: ZdfPtmdAttributes?,
	val captions: List<ZdfCaption?>?,
	val priorityList: List<ZdfPriority?>?
)

@Keep
data class ZdfPtmdAttributes(
	val duration: ZdfLong?,
	val geoLocation: ZdfString?,
	val fsk: ZdfString?
)

@Keep
data class ZdfString(val value: String?)

@Keep
data class ZdfLong(val value: Long?)

@Keep
data class ZdfCaption(val format: String?, val language: String?, val uri: String?)

@Keep
data class ZdfPriority(val formitaeten: List<ZdfFormat?>?)

@Keep
data class ZdfFormat(val mimeType: String?, val facets: List<String?>?, val qualities: List<ZdfQuality?>?)

@Keep
data class ZdfQuality(val quality: String?, val highestVerticalResolution: Int?, val audio: ZdfAudio?)

@Keep
data class ZdfAudio(val tracks: List<ZdfTrack?>?)

@Keep
data class ZdfTrack(@SerializedName("class") val audioClass: String?, val language: String?, val uri: String?)

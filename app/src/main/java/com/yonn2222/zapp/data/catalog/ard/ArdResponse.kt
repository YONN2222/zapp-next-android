package com.yonn2222.zapp.data.catalog.ard

import androidx.annotation.Keep

// Parts of the ARD Mediathek answers that the app reads. Gson leaves missing fields empty,
// so everything is nullable.

/** Answer of a page, a series (grouping) or a single video (item). */
@Keep
data class ArdPage(
	val widgets: List<ArdWidget>? = null,
	val synopsis: String? = null,
	val image: ArdImage? = null,
	val publicationService: ArdPublicationService? = null,
	val fskRating: String? = null
)

/** Row of a page, season of a series or player of a video. Search answers have the same form. */
@Keep
data class ArdWidget(
	val id: String? = null,
	val type: String? = null,
	val compilationType: String? = null,
	val title: String? = null,
	val teasers: List<ArdTeaser>? = null,
	val pagination: ArdPagination? = null,
	val links: ArdLinks? = null,

	// only filled for the player of a video
	val synopsis: String? = null,
	val image: ArdImage? = null,
	val broadcastedOn: String? = null,
	val blockedByFsk: Boolean? = null,
	val geoblocked: Boolean? = null,
	val maturityContentRating: String? = null,
	val publicationService: ArdPublicationService? = null,
	val show: ArdShow? = null,
	val mediaCollection: ArdMediaCollection? = null
)

@Keep
data class ArdPagination(
	val pageSize: Int? = null,
	val totalElements: Int? = null
)

@Keep
data class ArdTeaser(
	val type: String? = null,
	val coreAssetType: String? = null,
	val longTitle: String? = null,
	val mediumTitle: String? = null,
	val shortTitle: String? = null,
	val duration: Int? = null,
	val broadcastedOn: String? = null,
	val availableTo: String? = null,
	val isChildContent: Boolean? = null,
	val maturityContentRating: String? = null,
	val binaryFeatures: List<String>? = null,
	val images: ArdImages? = null,
	val publicationService: ArdPublicationService? = null,
	val show: ArdShow? = null,
	val links: ArdLinks? = null
)

@Keep
data class ArdLinks(
	val self: ArdLink? = null,
	val target: ArdLink? = null
)

@Keep
data class ArdLink(
	val id: String? = null,
	val href: String? = null
)

@Keep
data class ArdImages(
	val aspect16x9: ArdImage? = null,
	val aspect3x4: ArdImage? = null
)

@Keep
data class ArdImage(val src: String? = null)

@Keep
data class ArdPublicationService(val name: String? = null)

@Keep
data class ArdShow(val title: String? = null)

@Keep
data class ArdMediaCollection(val embedded: ArdPlayback? = null)

@Keep
data class ArdPlayback(
	val meta: ArdMeta? = null,
	val streams: List<ArdStream>? = null,
	val subtitles: List<ArdSubtitle>? = null,
	val isGeoBlocked: Boolean? = null
)

@Keep
data class ArdMeta(
	val durationSeconds: Int? = null,
	val seriesTitle: String? = null,
	val maturityContentRating: ArdAgeRating? = null
)

@Keep
data class ArdAgeRating(
	val age: Int? = null,
	val isBlocked: Boolean? = null
)

@Keep
data class ArdStream(
	val kind: String? = null,
	val media: List<ArdMedia>? = null
)

@Keep
data class ArdMedia(
	val url: String? = null,
	val mimeType: String? = null,
	val maxHResolutionPx: Int? = null,
	val audios: List<ArdAudio>? = null
)

@Keep
data class ArdAudio(val kind: String? = null, val languageCode: String? = null)

@Keep
data class ArdSubtitle(
	val languageCode: String? = null,
	val sources: List<ArdSubtitleSource>? = null
)

@Keep
data class ArdSubtitleSource(
	val kind: String? = null,
	val url: String? = null
)

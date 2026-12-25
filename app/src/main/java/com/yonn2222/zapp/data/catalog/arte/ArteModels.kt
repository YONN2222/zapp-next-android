package com.yonn2222.zapp.data.catalog.arte

import androidx.annotation.Keep

/** Answer of the page and collection endpoints. */
@Keep
data class ArtePage(val zones: List<ArteZone>?)

@Keep
data class ArteZone(
	val code: String?,
	val title: String?,
	val displayOptions: ArteDisplayOptions?,
	val content: ArteContent?
)

@Keep
data class ArteDisplayOptions(val template: String?)

/** Content of a zone, also the answer for the following pages of a zone. */
@Keep
data class ArteContent(
	val data: List<ArteTeaser>?,
	val pagination: ArtePagination?
)

@Keep
data class ArtePagination(val links: ArteLinks?)

@Keep
data class ArteLinks(val next: String?)

@Keep
data class ArteTeaser(
	val programId: String?,
	val kind: ArteKind?,
	val title: String?,
	val subtitle: String?,
	val shortDescription: String?,
	val mainImage: ArteImage?,
	val duration: Int?,
	val ageRating: Int?,
	val availability: ArteAvailability?,
	val episodeInfo: ArteEpisodeInfo?,
	val geoblocking: ArteGeoblocking?
)

/** @param code name of a region, for example "DE_FR" or "ALL" */
@Keep
data class ArteGeoblocking(val code: String?, val inclusion: List<String>?, val exclusion: List<String>?)

@Keep
data class ArteKind(val code: String?, val isCollection: Boolean?)

/** @param url contains `__SIZE__` instead of the size */
@Keep
data class ArteImage(val url: String?)

@Keep
data class ArteAvailability(val start: String?, val end: String?)

@Keep
data class ArteEpisodeInfo(val episode: Int?)

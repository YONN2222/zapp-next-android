package com.yonn2222.zapp.data.catalog.srf

import androidx.annotation.Keep
import com.google.gson.JsonArray

/* Parts of the SRF answers. Gson ignores Kotlin's null checks, so everything is nullable. */

@Keep
data class SrfMediaList(val mediaList: List<SrfMedia>?)

/** A video in a list, or the chapter of a [SrfMediaComposition]. */
@Keep
data class SrfMedia(
	val id: String?,
	val urn: String?,
	val type: String?,
	val title: String?,
	val lead: String?,
	val description: String?,
	val imageUrl: String?,
	val date: String?,

	/** Milliseconds. */
	val duration: Long?,
	val validTo: String?,
	val blockReason: String?,
	val show: SrfShow?,
	val resourceList: List<SrfResource>?
)

@Keep
data class SrfShow(
	val id: String?,
	val title: String?,
	val lead: String?,
	val imageUrl: String?,
	val posterImageUrl: String?,
	val posterImageIsFallbackUrl: Boolean?,
	val transmission: String?,
	val numberOfEpisodes: Int?,

	/** Contains ids in the list of all shows and objects in the other answers. */
	val topicList: JsonArray?
)

@Keep
data class SrfShowList(val data: List<SrfShow>?)

@Keep
data class SrfSearchResult(val searchResultShowList: List<SrfShow>?)

/** @param next address of the following, older episodes */
@Keep
data class SrfEpisodeComposition(val show: SrfShow?, val episodeList: List<SrfEpisode>?, val next: String?)

@Keep
data class SrfEpisode(val mediaList: List<SrfMedia>?)

@Keep
data class SrfMediaComposition(val chapterUrn: String?, val show: SrfShow?, val chapterList: List<SrfMedia>?)

/** @param drmList only exists for protected streams, which the app can not play */
@Keep
data class SrfResource(
	val url: String?,
	val mimeType: String?,
	val quality: String?,
	val tokenType: String?,
	val drmList: JsonArray?,
	val audioTrackList: List<SrfAudioTrack>?
)

@Keep
data class SrfAudioTrack(val isAudioDescription: Boolean?)

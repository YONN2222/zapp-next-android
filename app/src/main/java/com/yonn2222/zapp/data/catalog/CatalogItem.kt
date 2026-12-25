package com.yonn2222.zapp.data.catalog

import androidx.annotation.Keep
import org.joda.time.DateTime

@Keep
enum class CatalogItemKind {
	Series,
	Video,
	Live
}

/** @return 12 for "FSK12" and "FSK 12", null for "none" */
fun minimumAge(rating: String?): Int? = rating?.filter { it.isDigit() }?.toIntOrNull()

/** Series, film, episode or live stream as shown on a card. */
@Keep
data class CatalogItem(

	/** Only unique together with [source]. */
	val id: String,
	val source: Broadcaster,
	val kind: CatalogItemKind,
	val title: String,
	val subtitle: String? = null,
	val description: String? = null,
	val channel: String? = null,
	val landscapeImageUrl: String? = null,
	val portraitImageUrl: String? = null,
	val durationSeconds: Int? = null,
	val seasonCount: Int? = null,

	/** Address the source loads the details from, for sources where the id is not enough. */
	val detailsUrl: String? = null,

	// only for episodes, the first one is the libraryId of the series
	val seriesId: String? = null,
	val seasonTitle: String? = null,
	val episodeNumber: Int? = null,

	/** When the broadcaster removes the video, null if it does not say. */
	val availableUntil: DateTime? = null,

	/** The broadcaster says so, null if it says nothing. */
	val isForKids: Boolean? = null,
	val minimumAge: Int? = null,

	/** Where it can not be played, only as far as the lists of the broadcaster tell. */
	val countryLimit: CountryLimit? = null
) {

	/** Id of this item in the library, see [com.yonn2222.zapp.data.library.MediathekShow.apiId]. */
	val libraryId: String
		get() = "${source.key}:$id"
}

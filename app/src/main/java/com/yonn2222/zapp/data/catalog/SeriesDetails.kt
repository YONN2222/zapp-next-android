package com.yonn2222.zapp.data.catalog

import org.joda.time.DateTime

data class SeriesDetails(
	val item: CatalogItem,
	val seasons: List<Season>
)

/**
 * @param key what the source needs to load the episodes
 * @param firstPage only set if the source delivers it together with the series
 */
data class Season(
	val title: String,
	val key: String,
	val firstPage: EpisodePage? = null
)

/**
 * Part of the episodes of a season, in the order they are shown.
 *
 * @param nextPage what the source needs to load the following part, null at the end
 * @param isRunningShow the newest episode is the first one, like for news. Otherwise the episodes are ascending.
 */
data class EpisodePage(
	val episodes: List<Episode>,
	val nextPage: String?,
	val isRunningShow: Boolean
)

data class Episode(
	val item: CatalogItem,
	val number: Int?,
	val availableUntil: DateTime?,
	val publishedAt: DateTime? = null,
	val countryLimit: CountryLimit? = null,

	/** Can not be played in this country, as far as the list of the broadcaster tells. */
	val isBlocked: Boolean = false
)

/** If all are blocked the first one, whose page then says so. */
fun List<Episode>.firstPlayable(): Episode = find { !it.isBlocked } ?: first()

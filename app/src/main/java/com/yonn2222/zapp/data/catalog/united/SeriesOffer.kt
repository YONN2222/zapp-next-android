package com.yonn2222.zapp.data.catalog.united

import com.yonn2222.zapp.data.catalog.CatalogItem
import com.yonn2222.zapp.data.catalog.Episode
import com.yonn2222.zapp.data.catalog.EpisodePage
import com.yonn2222.zapp.data.catalog.Season
import com.yonn2222.zapp.data.catalog.comparableTitle
import org.joda.time.DateTime

/** A series as one broadcaster has it. */
data class SeriesOffer(val item: CatalogItem, val seasons: List<LoadedSeason>)

/** @param pages what is loaded of the episodes so far */
data class LoadedSeason(val season: Season, val pages: List<EpisodePage> = emptyList()) {

	val episodes: List<Episode>
		get() = pages.flatMap { it.episodes }.distinctBy { it.item.libraryId }

	val hasMoreEpisodes: Boolean
		get() = pages.isEmpty() || pages.last().nextPage != null
}

/**
 * A season of all broadcasters that have it.
 *
 * @param isRunningShow the newest episode is the first one
 * @param openParts seasons of single broadcasters with episodes that are not loaded yet
 */
data class UnitedSeason(
	val title: String,
	val number: Int?,
	val isRunningShow: Boolean,
	val episodes: List<UnitedEpisode>,
	val openParts: List<SeasonPart>
)

data class SeasonPart(val series: CatalogItem, val season: LoadedSeason)

/** @param offers the same episode at every broadcaster that has it */
data class UnitedEpisode(val offers: List<Episode>) {

	/** Has the texts and the picture for the list. */
	val shown: Episode
		get() = offers.first()

	val number: Int?
		get() = offers.firstNotNullOfOrNull { it.number }

	/** The end at the last broadcaster, null if one of them does not tell it. */
	val availableUntil: DateTime?
		get() {
			val ends = offers.map { it.availableUntil ?: return null }
			return ends.maxByOrNull { it.millis }
		}

	val libraryIds: List<String>
		get() = offers.map { it.item.libraryId }

	/** At everybody who has it. */
	val isBlocked: Boolean
		get() = offers.all { it.isBlocked }
}

/**
 * Whether two series with the same title are the same one. Without a common episode among the
 * loaded ones they are not.
 */
fun isSameSeries(first: SeriesOffer, second: SeriesOffer): Boolean {
	if (comparableTitle(first.item.title) != comparableTitle(second.item.title)) {
		return false
	}

	val (episodes, otherEpisodes) = identifyEpisodes(listOf(first, second))
	return episodes.any { episode -> otherEpisodes.any(episode::proves) }
}

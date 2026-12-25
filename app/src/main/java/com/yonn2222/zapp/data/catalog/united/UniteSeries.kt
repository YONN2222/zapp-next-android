package com.yonn2222.zapp.data.catalog.united

import com.yonn2222.zapp.data.catalog.comparableTitle
import com.yonn2222.zapp.data.catalog.isNumbered
import com.yonn2222.zapp.data.catalog.isYear
import com.yonn2222.zapp.data.catalog.number

/** Two episodes are the same one if a rule says so. Every rule is tried for all episodes before the next one. */
private val rules = listOf<(EpisodeIdentity, EpisodeIdentity) -> Boolean>(
	{ first, second -> first.hasSameNumber(second) && first.hasSameTitle(second) },
	{ first, second -> first.hasSameTitle(second) && first.hasSameLength(second) },
	{ first, second -> first.hasSameNumber(second) && !first.contradicts(second) }
)

/**
 * Makes one list of seasons of the same series at several broadcasters.
 *
 * @param offers the one that was opened first, its texts and pictures are shown
 */
fun uniteSeries(offers: List<SeriesOffer>): List<UnitedSeason> {
	val episodesBySeason = uniteEpisodes(identifyEpisodes(offers))
		.groupBy({ it.identity.season }, { UnitedEpisode(it.offers) })

	val partsBySeason = offers.zip(seasonNames(offers))
		.flatMap { (offer, names) -> names.zip(offer.seasons.map { SeasonPart(offer.item, it) }) }
		.groupBy({ it.first }, { it.second })

	return partsBySeason
		.map { (name, parts) -> uniteSeason(parts, episodesBySeason[name].orEmpty()) }
		// extras and specials have no number
		.sortedBy { it.number ?: Int.MAX_VALUE }
}

private fun uniteSeason(parts: List<SeasonPart>, episodes: List<UnitedEpisode>): UnitedSeason {
	val season = parts.first().season.season
	val firstPages = parts.mapNotNull { it.season.pages.firstOrNull() }
	// one broadcaster that knows the numbers is enough
	val isRunningShow = firstPages.isNotEmpty() && firstPages.all { it.isRunningShow }

	return UnitedSeason(
		title = season.title,
		number = season.number,
		isRunningShow = isRunningShow,
		episodes = if (isRunningShow) newestFirst(episodes) else episodes.sortedBy { it.number ?: Int.MAX_VALUE },
		openParts = parts.filter { it.season.hasMoreEpisodes }
	)
}

/** Keeps the order if a date is missing. */
private fun newestFirst(episodes: List<UnitedEpisode>): List<UnitedEpisode> {
	val dates = episodes.associateWith { it.shown.publishedAt?.millis }

	return if (dates.containsValue(null)) episodes else episodes.sortedByDescending { dates[it] }
}

/** The loaded episodes of every offer. */
fun identifyEpisodes(offers: List<SeriesOffer>): List<List<EpisodeIdentity>> {
	return offers.zip(seasonNames(offers)).map { (offer, names) ->
		offer.seasons.zip(names).flatMap { (season, name) ->
			season.episodes.map { EpisodeIdentity(it, name, offer.item.title) }
		}
	}
}

/** Names under which the seasons of all offers are compared, for example "1" for "Blood - Staffel 1". */
private fun seasonNames(offers: List<SeriesOffer>): List<List<String>> {
	val hasSeveralSeasons = offers.any { it.seasons.size > 1 }

	return offers.map { offer ->
		offer.seasons.map { (season) ->
			when {
				season.isNumbered || isYear(season.title) -> season.number.toString()
				// it could have the episodes of all seasons
				hasSeveralSeasons -> comparableTitle(season.title)
				else -> "1"
			}
		}
	}
}

private class Place(val identity: EpisodeIdentity) {
	val offers = mutableListOf(identity.episode)
}

private fun uniteEpisodes(episodesOfOffers: List<List<EpisodeIdentity>>): List<Place> {
	val places = mutableListOf<Place>()

	for (episodes in episodesOfOffers) {
		// a broadcaster has no episode twice, so every place gets at most one of them
		val freePlaces = places.toMutableList()
		var remainingEpisodes = episodes

		for (isSame in rules) {
			remainingEpisodes = remainingEpisodes.filter { episode ->
				val place = freePlaces.find { isSame(it.identity, episode) }
				if (place != null) {
					place.offers.add(episode.episode)
					freePlaces.remove(place)
				}
				place == null
			}
		}

		places += remainingEpisodes.map(::Place)
	}

	return places
}

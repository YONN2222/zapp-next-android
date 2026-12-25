package com.yonn2222.zapp.data.catalog.united

import com.yonn2222.zapp.data.catalog.CatalogItem
import com.yonn2222.zapp.data.catalog.Episode
import com.yonn2222.zapp.data.library.PersistedMediathekShow

sealed interface UnitedNextEpisode {

	data class Found(val season: UnitedSeason, val episode: UnitedEpisode) : UnitedNextEpisode

	/** The next one is among the [UnitedSeason.openParts] of this season. */
	data class NotLoaded(val season: UnitedSeason) : UnitedNextEpisode
}

/**
 * The started episode, or the one after a finished one. It does not matter which broadcaster has played it.
 *
 * @param startedShows the last played one first, like in the library
 * @return null if nothing was watched, after the last episode, and after an episode of a running
 * show, which goes on with its newest one
 */
fun findNextEpisode(seasons: List<UnitedSeason>, startedShows: List<PersistedMediathekShow>): UnitedNextEpisode? {
	val episodes = seasons.flatMap { season -> season.episodes.map { UnitedNextEpisode.Found(season, it) } }
	val lastWatched = lastPlayed(episodes.flatMap { it.episode.libraryIds }, startedShows) ?: return null
	val place = episodes.first { lastWatched.mediathekShow.apiId in it.episode.libraryIds }

	return when {
		!lastWatched.isFinished -> place
		place.season.isRunningShow -> null
		else -> findEpisodeAfter(place, seasons)
	}
}

private fun firstPlayable(season: UnitedSeason): UnitedEpisode? {
	return season.episodes.find { !it.isBlocked } ?: season.episodes.firstOrNull()
}

private fun findEpisodeAfter(place: UnitedNextEpisode.Found, seasons: List<UnitedSeason>): UnitedNextEpisode? {
	val season = place.season
	val nextEpisode = season.episodes.drop(season.episodes.indexOf(place.episode) + 1).find { !it.isBlocked }

	if (nextEpisode != null) {
		return UnitedNextEpisode.Found(season, nextEpisode)
	}
	if (season.openParts.isNotEmpty()) {
		return UnitedNextEpisode.NotLoaded(season)
	}

	val nextSeason = seasons.getOrNull(seasons.indexOf(season) + 1) ?: return null
	val firstEpisode = firstPlayable(nextSeason)

	return when {
		firstEpisode != null -> UnitedNextEpisode.Found(nextSeason, firstEpisode)
		nextSeason.openParts.isNotEmpty() -> UnitedNextEpisode.NotLoaded(nextSeason)
		else -> null
	}
}

/** @return the episode of the list that has this video at one of its broadcasters */
fun findEpisode(seasons: List<UnitedSeason>, libraryId: String): UnitedEpisode? {
	return seasons.firstNotNullOfOrNull { season -> season.episodes.find { libraryId in it.libraryIds } }
}

/**
 * Episode the player goes on with. In a running show that is the next newer one.
 *
 * @param ownNext what follows at the broadcaster that is playing, it also knows pages that are not
 * loaded at the others
 */
fun episodeAfter(seasons: List<UnitedSeason>, libraryId: String, ownNext: CatalogItem?): UnitedEpisode? {
	val season = seasons.find { findEpisode(listOf(it), libraryId) != null }

	if (season != null) {
		val index = season.episodes.indexOfFirst { libraryId in it.libraryIds }
		// running shows have the newest one on top
		val following = if (season.isRunningShow) season.episodes.take(index).reversed() else season.episodes.drop(index + 1)
		following.find { !it.isBlocked }?.let { return it }

		if (ownNext == null && !season.isRunningShow && season.openParts.isEmpty()) {
			return seasons.getOrNull(seasons.indexOf(season) + 1)?.let(::firstPlayable)
		}
	}

	return ownNext?.let { next ->
		findEpisode(seasons, next.libraryId)
			?: UnitedEpisode(listOf(Episode(next, next.episodeNumber, availableUntil = null)))
	}
}

/**
 * @param libraryIds of the same video at several broadcasters, or of all episodes of a series
 * @param startedShows the last played one first, like in the library
 */
fun lastPlayed(libraryIds: List<String>, startedShows: List<PersistedMediathekShow>): PersistedMediathekShow? {
	return startedShows.find { it.mediathekShow.apiId in libraryIds }
}

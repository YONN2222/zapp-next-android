package com.yonn2222.zapp.data.catalog

import com.yonn2222.zapp.data.library.MediathekShow
import com.yonn2222.zapp.data.library.PersistedMediathekShow
import com.yonn2222.zapp.data.library.toCatalogItem

/** Enough to find every episode of a normal series, news have thousands of them. */
private const val MAX_RUNNING_SHOW_PAGES = 10

data class NextEpisode(val seasonTitle: String?, val episode: Episode)

/** @return the last watched episode of a series if it is not finished, known without asking the broadcaster */
fun startedEpisode(lastWatched: PersistedMediathekShow?): NextEpisode? {
	val show = lastWatched?.mediathekShow
	val item = show?.toCatalogItem()

	if (item == null || lastWatched.isFinished) {
		return null
	}

	return NextEpisode(show.seasonTitle, Episode(item, show.episodeNumber, availableUntil = null))
}

/**
 * Episode the play button of a series starts: the last watched one if it is not finished. Otherwise
 * the newest one of a running show or the one after the last watched one.
 *
 * @param lastWatched episode of this series from the library
 * @return null if there are no episodes
 */
suspend fun CatalogRepository.findNextEpisode(
	series: SeriesDetails,
	lastWatched: PersistedMediathekShow?
): NextEpisode? {
	startedEpisode(lastWatched)?.let { return it }

	val start = findStart(series) ?: return null
	val startEpisode = NextEpisode(start.season.title, start.page.episodes.firstPlayable())

	if (lastWatched == null || start.page.isRunningShow) {
		return startEpisode
	}

	val show = lastWatched.mediathekShow
	val season = series.seasons.find { it.title == show.seasonTitle } ?: start.season
	val watched = findPlace(series.item, season, show.apiId) ?: return startEpisode

	return watched.next?.let { NextEpisode(season.title, it) }
		?: firstEpisodeAfterSeason(series, season)
		?: NextEpisode(season.title, watched.episode)
}

/**
 * Episode to play when this one has ended. In a running show that is the next newer one.
 *
 * @return null after the last episode and for shows that do not belong to a series
 */
suspend fun CatalogRepository.findEpisodeAfter(show: MediathekShow): CatalogItem? {
	val item = show.toCatalogItem()
	val seriesId = item?.seriesId ?: return null
	val series = loadSeries(
		CatalogItem(seriesId.substringAfter(':'), item.source, CatalogItemKind.Series, title = show.topic)
	)
	val season = series.seasons.find { it.title == show.seasonTitle } ?: return null
	val place = findPlace(series.item, season, show.apiId) ?: return null

	return if (place.isRunningShow) {
		place.previous?.item
	} else {
		(place.next ?: firstEpisodeAfterSeason(series, season)?.episode)?.item
	}
}

/** @return episodes of the latest season with the newest one first, of a running show only its last ones */
suspend fun CatalogRepository.loadNewestEpisodes(item: CatalogItem): List<Episode> {
	val series = loadSeries(item)
	val start = firstSeasonWithEpisodes(series.item, latestSeasonsFirst(series)) ?: return emptyList()

	if (start.page.isRunningShow) {
		return start.page.episodes
	}

	val episodes = start.page.episodes.toMutableList()
	var pageKey = start.page.nextPage

	while (pageKey != null) {
		val page = loadEpisodes(series.item, start.season, pageKey)
		episodes += page.episodes
		pageKey = page.nextPage
	}

	return episodes.reversed()
}

/** Extras and specials have no number and come last. */
private fun latestSeasonsFirst(series: SeriesDetails): List<Season> {
	val (numbered, others) = series.seasons.partition { it.number != null }
	return numbered.reversed() + others
}

private suspend fun CatalogRepository.firstEpisodeAfterSeason(series: SeriesDetails, season: Season): NextEpisode? {
	val laterSeasons = series.seasons.drop(series.seasons.indexOf(season) + 1)
	val next = firstSeasonWithEpisodes(series.item, laterSeasons)

	return next?.let { NextEpisode(it.season.title, it.page.episodes.firstPlayable()) }
}

private class SeasonStart(val season: Season, val page: EpisodePage)

/** The first season, or the latest one of a running show. */
private suspend fun CatalogRepository.findStart(series: SeriesDetails): SeasonStart? {
	val latestFirst = latestSeasonsFirst(series)

	if (latestFirst.any { isYear(it.title) }) {
		return firstSeasonWithEpisodes(series.item, latestFirst)
	}

	val first = firstSeasonWithEpisodes(series.item, series.seasons)

	if (first?.page?.isRunningShow != true) {
		return first
	}

	// a first season without numbers can also be a pilot film
	val latest = firstSeasonWithEpisodes(series.item, latestFirst)
	return if (latest?.page?.isRunningShow == true) latest else first
}

/** Seasons and pages can be empty if they only contain variants or trailers. */
private suspend fun CatalogRepository.firstSeasonWithEpisodes(
	series: CatalogItem,
	seasons: List<Season>
): SeasonStart? {
	for (season in seasons) {
		var pageKey: String? = null

		do {
			val page = loadEpisodes(series, season, pageKey)

			if (page.episodes.isNotEmpty()) {
				return SeasonStart(season, page)
			}
			pageKey = page.nextPage
		} while (pageKey != null)
	}

	return null
}

/** An episode with the nearest ones that can be played, in the order of the season. */
private class EpisodePlace(
	val previous: Episode?,
	val episode: Episode,
	val next: Episode?,
	val isRunningShow: Boolean
)

/** @return null if the season does not contain an episode with this id */
private suspend fun CatalogRepository.findPlace(
	series: CatalogItem,
	season: Season,
	libraryId: String
): EpisodePlace? {
	var episodes = emptyList<Episode>()
	var pageKey: String? = null
	var pageCount = 0

	do {
		val page = loadEpisodes(series, season, pageKey)
		episodes = (episodes + page.episodes).distinctBy { it.item.libraryId }
		pageKey = page.nextPage
		pageCount++

		val index = episodes.indexOfFirst { it.item.libraryId == libraryId }
		val next = episodes.drop(index + 1).find { !it.isBlocked }

		if (index >= 0 && (next != null || pageKey == null)) {
			return EpisodePlace(episodes.take(index).findLast { !it.isBlocked }, episodes[index], next, page.isRunningShow)
		}
	} while (pageKey != null && !(page.isRunningShow && pageCount == MAX_RUNNING_SHOW_PAGES))

	return null
}

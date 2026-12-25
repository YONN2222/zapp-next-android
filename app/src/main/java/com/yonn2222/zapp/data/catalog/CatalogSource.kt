package com.yonn2222.zapp.data.catalog

import com.yonn2222.zapp.data.library.MediathekShow

/**
 * Content of one broadcaster. Every function may throw when loading fails,
 * [CatalogRepository] takes care of errors, time limits, order and caching.
 */
interface CatalogSource {

	val broadcaster: Broadcaster

	/** @return no rows if the broadcaster has nothing for this page */
	suspend fun loadPage(page: CatalogPage): List<CatalogRow>

	/**
	 * The start page, if it is enough to load the rows of these groups, more rows do no harm.
	 * Most sources deliver all rows in one answer.
	 */
	suspend fun loadHome(groups: Set<String>): List<CatalogRow> = loadPage(CatalogPage.Home)

	/** @param key [CatalogRow.nextPage] or [RowPage.nextPage] */
	suspend fun loadRowPage(key: String): RowPage

	/** @return what the broadcaster recommends for this show, nothing if it does not */
	suspend fun loadRecommendations(item: CatalogItem): List<CatalogItem> = emptyList()

	/** Loads the list of seasons, their episodes follow with [loadEpisodes]. */
	suspend fun loadSeries(item: CatalogItem): SeriesDetails

	/** @param pageKey [EpisodePage.nextPage] of the previous part, null for the first one */
	suspend fun loadEpisodes(series: CatalogItem, season: Season, pageKey: String?): EpisodePage

	/**
	 * @return show with video urls, [CatalogRepository] sets its id and image
	 * @throws GeoBlockedException if the video is not available in this country
	 * @throws AgeBlockedException if the video is only available at night
	 */
	suspend fun loadVideo(item: CatalogItem): MediathekShow

	/**
	 * @param onlyWithSubtitles leaves out everything that has none or does not tell it
	 * @param pageKey [SearchPage.nextPage] of the previous part, null for the first one
	 */
	suspend fun search(query: String, onlyWithSubtitles: Boolean = false, pageKey: String? = null): SearchPage
}

package com.yonn2222.zapp.data.catalog

import com.yonn2222.zapp.data.library.MediathekShow
import java.io.IOException
import kotlin.time.Duration
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.delay

class FakeCatalogSource(override val broadcaster: Broadcaster) : CatalogSource {

	var rows = emptyList<CatalogRow>()

	var seasons = emptyList<Season>()

	var recommendations = emptyList<CatalogItem>()

	/** The key of a page is its position. */
	var searchPages = listOf(emptyList<SearchResult>())

	/** All pages of the row, the key of a page is its position. */
	var rowPages = emptyList<List<CatalogItem>>()

	/** Pages by the key of their season, the key of a page is its position. */
	var episodePages = emptyMap<String, List<EpisodePage>>()
	var error: Exception? = null
	var videoError: Exception? = null
	var failsForEpisodes = false

	/** Ids of episodes. */
	var blocked = emptySet<String>()
	var neverAnswers = false
	var searchTime = Duration.ZERO

	/** Pages are only answered after it. */
	var waiting: CompletableDeferred<Unit>? = null

	/** Called before a video is answered. */
	var beforeVideo: suspend () -> Unit = {}
	var videoUrl = "https://example.com/video.mp4"
	var lastQuery: String? = null
	var pageRequests = 0
	val episodeRequests = mutableListOf<Pair<String, String?>>()

	fun item(id: String) = CatalogItem(id, broadcaster, CatalogItemKind.Video, "Title $id")

	fun row(id: String) = CatalogRow(id, "Row $id", listOf(item(id)))

	/** Several lists of ids are several pages. */
	fun addSeason(title: String, vararg pages: List<String>, isNumbered: Boolean = true) {
		var number = 0
		val episodePages = pages.mapIndexed { index, ids ->
			EpisodePage(
				episodes = ids.map { Episode(item(it), if (isNumbered) ++number else null, null, isBlocked = it in blocked) },
				nextPage = (index + 1).takeIf { it < pages.size }?.toString(),
				isRunningShow = !isNumbered
			)
		}

		seasons += Season(title, key = title)
		this.episodePages += title to episodePages
	}

	override suspend fun loadPage(page: CatalogPage): List<CatalogRow> {
		pageRequests++
		if (neverAnswers) awaitCancellation()
		waiting?.await()
		error?.let { throw it }
		return rows
	}

	override suspend fun loadRowPage(key: String): RowPage {
		error?.let { throw it }
		val position = key.toInt()
		return RowPage(rowPages[position], (position + 1).takeIf { it < rowPages.size }?.toString())
	}

	override suspend fun search(query: String, onlyWithSubtitles: Boolean, pageKey: String?): SearchPage {
		lastQuery = query
		if (neverAnswers) awaitCancellation()
		delay(searchTime)
		error?.let { throw it }
		val position = pageKey?.toInt() ?: 0
		return SearchPage(searchPages[position], (position + 1).takeIf { it < searchPages.size }?.toString())
	}

	override suspend fun loadRecommendations(item: CatalogItem): List<CatalogItem> {
		error?.let { throw it }
		return recommendations
	}

	override suspend fun loadSeries(item: CatalogItem): SeriesDetails {
		error?.let { throw it }
		return SeriesDetails(item, seasons)
	}

	override suspend fun loadEpisodes(series: CatalogItem, season: Season, pageKey: String?): EpisodePage {
		episodeRequests += season.key to pageKey
		if (failsForEpisodes) throw IOException()
		error?.let { throw it }
		return episodePages.getValue(season.key)[pageKey?.toInt() ?: 0]
	}

	/** Age that only the page of a video names. */
	var videoAge: Int? = null

	override suspend fun loadVideo(item: CatalogItem): MediathekShow {
		beforeVideo()
		(videoError ?: error)?.let { throw it }
		return MediathekShow(
			apiId = "ignored",
			title = item.title,
			channel = "ZDF",
			videoUrl = videoUrl,
			minimumAge = videoAge
		)
	}
}

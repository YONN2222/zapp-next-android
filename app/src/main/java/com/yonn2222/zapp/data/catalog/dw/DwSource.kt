package com.yonn2222.zapp.data.catalog.dw

import com.yonn2222.zapp.data.catalog.Broadcaster
import com.yonn2222.zapp.data.catalog.Cached
import com.yonn2222.zapp.data.catalog.CatalogItem
import com.yonn2222.zapp.data.catalog.CatalogPage
import com.yonn2222.zapp.data.catalog.CatalogRow
import com.yonn2222.zapp.data.catalog.CatalogSource
import com.yonn2222.zapp.data.catalog.EpisodePage
import com.yonn2222.zapp.data.catalog.RowPage
import com.yonn2222.zapp.data.catalog.SearchPage
import com.yonn2222.zapp.data.catalog.SearchResult
import com.yonn2222.zapp.data.catalog.Season
import com.yonn2222.zapp.data.catalog.SeriesDetails
import com.yonn2222.zapp.data.catalog.loadEach
import com.yonn2222.zapp.data.catalog.shortRow
import com.yonn2222.zapp.data.library.MediathekShow
import com.yonn2222.zapp.data.network.loadJson
import java.io.IOException
import okhttp3.OkHttpClient

private const val API_URL = "https://api.dw.com/api"

/** DW has no category for documentaries, so the long videos count as such. */
private const val DOCUMENTARY_SECONDS = 20 * 60
private const val RECENT_PAGES = 3

/** DW has one list of all German videos, the newest first. It needs no key or login. */
class DwSource(private val httpClient: OkHttpClient) : CatalogSource {

	override val broadcaster = Broadcaster.Dw

	/** Every search needs the same ones. */
	private var recentVideos: Cached<List<SearchResult>>? = null

	override suspend fun loadPage(page: CatalogPage): List<CatalogRow> {
		return when (page) {
			CatalogPage.Home -> listOf(shortRow("latest", "Neu bei DW", loadVideos(page = 1).map { it.item }))
			CatalogPage.Documentaries -> {
				val videos = loadRecentVideos().map { it.item }
				val longVideos = videos.filter { (it.durationSeconds ?: 0) >= DOCUMENTARY_SECONDS }
				listOf(shortRow("documentaries", "Reportagen von DW", longVideos))
			}
			CatalogPage.Series, CatalogPage.Films, CatalogPage.Kids -> emptyList()
		}
	}

	override suspend fun loadRowPage(key: String) = RowPage(emptyList(), nextPage = null)

	override suspend fun loadSeries(item: CatalogItem): SeriesDetails {
		throw IOException("DW has no series.")
	}

	override suspend fun loadEpisodes(series: CatalogItem, season: Season, pageKey: String?): EpisodePage {
		throw IOException("DW has no series.")
	}

	override suspend fun loadVideo(item: CatalogItem): MediathekShow {
		return httpClient.loadJson("$API_URL/detail/video/${item.id}", DwDetail::class.java).toShow(item.id)
	}

	// The API has no search, so only the newest three pages are searched
	override suspend fun search(query: String, onlyWithSubtitles: Boolean, pageKey: String?): SearchPage {
		if (onlyWithSubtitles) {
			return SearchPage(emptyList(), nextPage = null)
		}

		val results = loadRecentVideos().filter { (item) ->
			item.title.contains(query, ignoreCase = true) ||
				item.description.orEmpty().contains(query, ignoreCase = true)
		}
		return SearchPage(results, nextPage = null)
	}

	private suspend fun loadRecentVideos(): List<SearchResult> {
		recentVideos?.takeIf { it.isFresh(System.currentTimeMillis()) }?.let { return it.value }

		return loadEach(1..RECENT_PAGES) { loadVideos(it) }.flatten()
			.also { recentVideos = Cached(it, System.currentTimeMillis()) }
	}

	private suspend fun loadVideos(page: Int): List<SearchResult> {
		val list = httpClient.loadJson("$API_URL/list/mediacenter/1?pageIndex=$page", DwList::class.java)
		return list.items.orEmpty().mapNotNull { it.toSearchResult() }
	}
}

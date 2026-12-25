package com.yonn2222.zapp.data.catalog.srf

import com.yonn2222.zapp.data.catalog.Broadcaster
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
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient

private const val LAYER_URL = "https://il.srgssr.ch/integrationlayer/2.0"
private const val SHOWS_URL = "https://www.srf.ch/play/v3/api/srf/production/shows?onlyActiveShows=true"

private const val SERIES_TOPIC = "fa793c13-bebc-41b9-9710-bf8a34192c15"
private const val DOCUMENTARY_TOPIC = "516421f0-ec89-43ba-823b-1b5ceec262f3"

/** SRF shows its films as the episodes of one show. */
private const val FILM_SHOW_ID = "c5f011e6-e1d0-0001-94b7-cb557740172f"

/** Names of the lists of videos and the titles of their rows. */
private val HOME_LISTS = listOf("trending" to "Beliebt bei SRF", "latestEpisodes" to "Neu bei SRF")

/** More than a row shows, because variants are left out afterwards. */
private const val VIDEOS_PER_ROW = 40
private const val EPISODES_PER_PAGE = 100

/** SRF needs no key or login. */
class SrfSource(private val httpClient: OkHttpClient) : CatalogSource {

	override val broadcaster = Broadcaster.Srf

	override suspend fun loadPage(page: CatalogPage): List<CatalogRow> {
		return when (page) {
			CatalogPage.Home -> loadEach(HOME_LISTS) { (list, title) -> loadVideoRow(list, title) }
			CatalogPage.Series -> listOf(loadShowRow("series", "Serien von SRF", SERIES_TOPIC))
			CatalogPage.Films -> listOf(
				shortRow("films", "Filme von SRF", loadEpisodeList(FILM_SHOW_ID, VIDEOS_PER_ROW).toItems())
			)
			CatalogPage.Documentaries -> listOf(
				loadShowRow("documentaries", "Dokus und Reportagen von SRF", DOCUMENTARY_TOPIC)
			)
			CatalogPage.Kids -> emptyList()
		}
	}

	override suspend fun loadRowPage(key: String) = RowPage(emptyList(), nextPage = null)

	override suspend fun loadSeries(item: CatalogItem): SeriesDetails {
		val composition = loadEpisodeList(item.id, EPISODES_PER_PAGE)

		return SeriesDetails(
			item = item.copy(description = composition.show?.lead ?: item.description),
			seasons = composition.toSeasons(item.title)
		)
	}

	/** The key of a page is its address, the first one is part of the series answer. */
	override suspend fun loadEpisodes(series: CatalogItem, season: Season, pageKey: String?): EpisodePage {
		val url = pageKey ?: throw IOException("Season has no episodes.")

		return httpClient.loadJson(url, SrfEpisodeComposition::class.java).toEpisodePage()
	}

	override suspend fun loadVideo(item: CatalogItem): MediathekShow {
		val url = "$LAYER_URL/mediaComposition/byUrn/urn:srf:video:${item.id}.json"
		return httpClient.loadJson(url, SrfMediaComposition::class.java).toShow(item.id)
	}

	/** Only finds shows. Their answers do not tell whether there are subtitles. */
	override suspend fun search(query: String, onlyWithSubtitles: Boolean, pageKey: String?): SearchPage {
		if (onlyWithSubtitles) {
			return SearchPage(emptyList(), nextPage = null)
		}

		val url = "$LAYER_URL/srf/searchResultShowList".toHttpUrl().newBuilder()
			.addQueryParameter("q", query)
			.addQueryParameter("pageSize", "24")
			.build()
		val shows = httpClient.loadJson(url.toString(), SrfSearchResult::class.java).searchResultShowList.orEmpty()

		return SearchPage(shows.mapNotNull { it.toItem() }.map { SearchResult(it) }, nextPage = null)
	}

	private suspend fun loadVideoRow(list: String, title: String): CatalogRow {
		val url = "$LAYER_URL/srf/mediaList/video/$list?pageSize=$VIDEOS_PER_ROW"
		val videos = httpClient.loadJson(url, SrfMediaList::class.java).mediaList.orEmpty()

		return shortRow(list, title, toItemsWithSeries(videos))
	}

	private suspend fun loadShowRow(id: String, title: String, topicId: String): CatalogRow {
		return shortRow(id, title, httpClient.loadJson(SHOWS_URL, SrfShowList::class.java).itemsOfTopic(topicId))
	}

	private suspend fun loadEpisodeList(showId: String, pageSize: Int): SrfEpisodeComposition {
		val url = "$LAYER_URL/episodeComposition/latestByShow/byUrn/urn:srf:show:tv:$showId?pageSize=$pageSize"
		return httpClient.loadJson(url, SrfEpisodeComposition::class.java)
	}
}

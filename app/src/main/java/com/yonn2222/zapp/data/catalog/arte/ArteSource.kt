package com.yonn2222.zapp.data.catalog.arte

import com.yonn2222.zapp.data.catalog.Broadcaster
import com.yonn2222.zapp.data.catalog.CatalogItem
import com.yonn2222.zapp.data.catalog.CatalogItemKind
import com.yonn2222.zapp.data.catalog.CatalogPage
import com.yonn2222.zapp.data.catalog.CatalogRow
import com.yonn2222.zapp.data.catalog.CatalogSource
import com.yonn2222.zapp.data.catalog.EpisodePage
import com.yonn2222.zapp.data.catalog.RowGroups
import com.yonn2222.zapp.data.catalog.RowPage
import com.yonn2222.zapp.data.catalog.SearchPage
import com.yonn2222.zapp.data.catalog.Season
import com.yonn2222.zapp.data.catalog.SeriesDetails
import com.yonn2222.zapp.data.library.MediathekShow
import com.yonn2222.zapp.data.network.loadJson
import java.io.IOException
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.OkHttpClient
import org.joda.time.DateTime

private const val CATALOG_URL = "https://api.arte.tv/api/emac/v4/de/web"
private const val PLAYER_URL = "https://api.arte.tv/api/player/v2/config/de"

class ArteSource(private val httpClient: OkHttpClient, private val rowGroups: RowGroups) : CatalogSource {

	override val broadcaster = Broadcaster.Arte

	override suspend fun loadPage(page: CatalogPage): List<CatalogRow> {
		val code = when (page) {
			// without a page for children, only the rows for them stay
			CatalogPage.Home, CatalogPage.Kids -> "HOME"
			CatalogPage.Series -> "SER"
			CatalogPage.Films -> "CIN"
			CatalogPage.Documentaries -> "DOR"
		}

		val rows = toRows(load("$CATALOG_URL/pages/$code/", ArtePage::class.java))
		return rowGroups.select(rows, { it.title }, { it.id })
	}

	/** The key is the address of the page. */
	override suspend fun loadRowPage(key: String): RowPage {
		val content = load(key, ArteContent::class.java)
		val items = content.data.orEmpty().mapNotNull { toItem(it, withPortrait = false) }

		return RowPage(items, content.pagination?.links?.next)
	}

	/** "Auch interessant für Sie" of a video, "Zum selben Thema" of a series. */
	override suspend fun loadRecommendations(item: CatalogItem): List<CatalogItem> {
		val isSeries = item.kind == CatalogItemKind.Series
		val path = if (isSeries) "collections" else "programs"
		val zone = if (isSeries) "collection_associated_" else "program_recommendations_"

		return load("$CATALOG_URL/$path/${item.id}/", ArtePage::class.java).zones.orEmpty()
			.filter { it.code?.startsWith(zone) == true }
			.flatMap { it.content?.data.orEmpty() }
			.mapNotNull { toItem(it, withPortrait = false) }
	}

	override suspend fun loadSeries(item: CatalogItem): SeriesDetails {
		val collection = load("$CATALOG_URL/collections/${item.id}/", ArtePage::class.java)
		val header = collectionHeader(collection)
		val collectionTitle = header?.title ?: item.title

		val seasons = seasonZones(collection).map { zone ->
			val isSeason = zone.code.orEmpty().startsWith("collection_subcollection_")
			val title = if (isSeason) zone.title ?: collectionTitle else collectionTitle

			Season(title, zone.code.orEmpty(), firstPage = toEpisodePage(title, zone.content, isFirstPage = true))
		}

		return SeriesDetails(
			item = item.copy(description = header?.shortDescription ?: item.description),
			seasons = seasons
		)
	}

	/** The key of a page is its address, the first one is part of the series answer. */
	override suspend fun loadEpisodes(series: CatalogItem, season: Season, pageKey: String?): EpisodePage {
		val url = pageKey ?: throw IOException("Season has no episodes.")

		return toEpisodePage(season.title, load(url, ArteContent::class.java), isFirstPage = false)
	}

	override suspend fun loadVideo(item: CatalogItem): MediathekShow {
		val config = load("$PLAYER_URL/${item.id}", ArtePlayerConfig::class.java)
		return toShow(item.id, config, DateTime.now())
	}

	/** The key of a page is its address. The answers do not tell whether there are subtitles. */
	override suspend fun search(query: String, onlyWithSubtitles: Boolean, pageKey: String?): SearchPage {
		if (onlyWithSubtitles) {
			return SearchPage(emptyList(), nextPage = null)
		}

		return toSearchPage(if (pageKey == null) loadSearch(query) else load(pageKey, ArteContent::class.java))
	}

	private suspend fun loadSearch(query: String): ArteContent? {
		val url = "$CATALOG_URL/pages/SEARCH/".toHttpUrl().newBuilder()
			.addQueryParameter("page", "1")
			.addQueryParameter("query", query)
			.build()

		return load(url.toString(), ArtePage::class.java).zones.orEmpty()
			.find { it.code == "listing_SEARCH" }
			?.content
	}

	/** Addresses of further pages come from the answers, which could point anywhere. */
	private suspend fun <T> load(url: String, type: Class<T>): T {
		val address = url.toHttpUrlOrNull()

		if (address?.isHttps != true || address.host != "api.arte.tv") {
			throw IOException("Not an address of ARTE.")
		}
		return httpClient.loadJson(url, type)
	}
}

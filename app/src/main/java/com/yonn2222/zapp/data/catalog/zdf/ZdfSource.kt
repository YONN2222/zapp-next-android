package com.yonn2222.zapp.data.catalog.zdf

import com.yonn2222.zapp.data.catalog.Broadcaster
import com.yonn2222.zapp.data.catalog.CatalogItem
import com.yonn2222.zapp.data.catalog.CatalogPage
import com.yonn2222.zapp.data.catalog.CatalogRow
import com.yonn2222.zapp.data.catalog.CatalogSource
import com.yonn2222.zapp.data.catalog.EpisodePage
import com.yonn2222.zapp.data.catalog.RowGroups
import com.yonn2222.zapp.data.catalog.RowPage
import com.yonn2222.zapp.data.catalog.SearchPage
import com.yonn2222.zapp.data.catalog.Season
import com.yonn2222.zapp.data.catalog.SeriesDetails
import com.yonn2222.zapp.data.catalog.checkCountry
import com.yonn2222.zapp.data.catalog.completeSeason
import com.yonn2222.zapp.data.catalog.isRunningShow
import com.yonn2222.zapp.data.catalog.loadEach
import com.yonn2222.zapp.data.library.MediathekShow
import com.yonn2222.zapp.data.live.program.StoredShow
import java.io.IOException
import okhttp3.OkHttpClient
import org.joda.time.DateTime

private const val HOME_ROWS = 30

/** The server does not allow more. */
private const val ITEMS_PER_ROW = 26

private const val EPISODES_PER_PAGE = 48
private const val SEARCH_RESULTS = 24
private const val ZDF_LIVE_STREAM = "zdf-live-beitrag-100"
private const val ZDF_KIDS_PAGE = "curated-collection-zdftivi-startseite-100"

/** ZDF including ZDFneo, ZDFinfo, 3sat and KiKA. */
class ZdfSource(private val httpClient: OkHttpClient, private val rowGroups: RowGroups) : CatalogSource {

	private val api = ZdfApi(httpClient)

	override val broadcaster = Broadcaster.Zdf

	override suspend fun loadPage(page: CatalogPage): List<CatalogRow> {
		return when (page) {
			CatalogPage.Home -> rowGroups.select(loadCuratedRows(api.homeCanonical()), { it.title }, { it.id })
			CatalogPage.Series -> loadCategory("pub-form-10010")
			CatalogPage.Films -> loadCategory("pub-form-10004")
			CatalogPage.Documentaries -> loadCategory("pub-form-10003")
			CatalogPage.Kids -> loadKidsRows()
		}
	}

	override suspend fun loadSeries(item: CatalogItem): SeriesDetails {
		val series = api.query(ZDF_SERIES_QUERY, "smartCollectionByCanonical", ZdfSeries::class.java) {
			mapOf("canonical" to item.id)
		}
		val seasons = series.seasonList?.nodes?.filterNotNull()
			?: throw IOException("ZDF series has no seasons.")

		return SeriesDetails(
			item = item.copy(description = series.teaser?.description ?: item.description),
			// a season is only found by its position in the list
			seasons = seasons.mapIndexed { index, season ->
				Season(season.title ?: "Staffel ${season.number}", key = index.toString())
			}
		)
	}

	/** The key of a page is the sort direction and the position behind the previous page. */
	override suspend fun loadEpisodes(series: CatalogItem, season: Season, pageKey: String?): EpisodePage {
		if (pageKey != null) {
			val (direction, cursor) = pageKey.split(' ')
			return loadEpisodePage(series.id, season, direction, cursor)
		}

		val newestFirst = loadEpisodePage(series.id, season, "DESC", cursor = null)

		return when {
			newestFirst.nextPage == null -> completeSeason(season.title, newestFirst.episodes)
			newestFirst.isRunningShow -> newestFirst
			else -> loadEpisodePage(series.id, season, "ASC", cursor = null)
		}
	}

	override suspend fun loadVideo(item: CatalogItem): MediathekShow {
		val video = api.query(ZDF_VIDEO_QUERY, "videoByCanonical", ZdfVideo::class.java) {
			mapOf("canonical" to item.id)
		}
		video.checkAge()

		val ptmdTemplate = video.mainMedia()?.ptmdTemplate ?: throw IOException("ZDF video has no stream.")
		val ptmd = api.ptmd(ptmdTemplate)
		val show = video.toShow(ptmd)

		if (ptmd.isLimitedToCountries) {
			show.hlsUrl?.let { httpClient.checkCountry(it) }
		}

		return show
	}


	/** The key of a page is the position behind the previous one. */
	override suspend fun search(query: String, onlyWithSubtitles: Boolean, pageKey: String?): SearchPage {
		return api.query(ZDF_SEARCH_QUERY, "searchDocuments", ZdfSearch::class.java) {
			mapOf(
				"query" to query,
				"first" to SEARCH_RESULTS,
				"after" to pageKey,
				"filters" to mapOf("language" to if (onlyWithSubtitles) listOf("UT") else emptyList())
			)
		}.toSearchPage()
	}

	/** The key is the category, the tab and the position behind the previous page. */
	override suspend fun loadRowPage(key: String): RowPage {
		val (collectionId, tabId, cursor) = key.split(' ')
		val tab = loadTab(collectionId, tabId, cursor)

		return RowPage(tab.smartCollections.toItems(), nextPageKey(collectionId, tabId, tab))
	}

	/** @return picture of the running show by the id of the live channel */
	suspend fun loadLiveImages(): Map<String, String> {
		val stream = loadCuratedRows(api.homeCanonical()).flatMap { it.items }.find { it.id == ZDF_LIVE_STREAM }
		val imageUrl = stream?.landscapeImageUrl ?: return emptyMap()

		return mapOf("zdf" to imageUrl)
	}

	/** @return programme of the main channel */
	suspend fun loadProgram(from: DateTime, to: DateTime): List<StoredShow> {
		return api.query(ZDF_PROGRAM_QUERY, "epg", Array<ZdfProgram>::class.java) {
			mapOf(
				"filter" to mapOf(
					"broadcasterIds" to listOf(ZDF_CHANNEL),
					"from" to from.toString(),
					"to" to to.toString()
				)
			)
		}.toList().toShows()
	}

	/** Everything on the page of ZDFtivi is for children, but single videos do not say so. */
	private suspend fun loadKidsRows(): List<CatalogRow> {
		return rowGroups.select(loadCuratedRows(ZDF_KIDS_PAGE), { it.title }, { it.id }, isKidsPage = true)
			.map { row -> row.copy(items = row.items.map { it.copy(isForKids = true) }) }
	}

	private suspend fun loadCuratedRows(canonical: String): List<CatalogRow> {
		return api.query(ZDF_HOME_QUERY, "curatedCollectionByCanonical", ZdfHome::class.java) {
			mapOf("canonical" to canonical, "rows" to HOME_ROWS, "teasers" to ITEMS_PER_ROW)
		}.toRows()
	}

	/** One row per tab of the category page. */
	private suspend fun loadCategory(collectionId: String): List<CatalogRow> {
		val tabs = loadTab(collectionId, tabId = null).tabs.orEmpty()
			.filterNotNull()
			.filter { it.id != null && it.label != null }
		val selectedTabs = rowGroups.select(tabs, { it.label!! }, { it.id!! })

		return loadEach(selectedTabs) { tab ->
			val content = loadTab(collectionId, tab.id)

			CatalogRow(
				id = tab.id!!,
				title = tab.label!!,
				items = content.smartCollections.toItems(),
				nextPage = nextPageKey(collectionId, tab.id, content)
			)
		}
	}

	private fun nextPageKey(collectionId: String, tabId: String, tab: ZdfCategory): String? {
		val cursor = tab.pageInfo?.takeIf { it.hasNextPage == true }?.endCursor ?: return null
		return "$collectionId $tabId $cursor"
	}

	private suspend fun loadTab(collectionId: String, tabId: String?, cursor: String? = null): ZdfCategory {
		return api.query(ZDF_CATEGORY_QUERY, "metaCollectionContent", ZdfCategory::class.java) { session ->
			val input = mapOf(
				"appId" to session.webAppId,
				"pagination" to mapOf("first" to ITEMS_PER_ROW, "after" to cursor),
				"user" to mapOf("abGroup" to "gruppe-a", "userSegment" to "segment_0"),
				"tabId" to tabId
			)

			mapOf("collectionId" to collectionId, "input" to input)
		}
	}

	private suspend fun loadEpisodePage(
		canonical: String,
		season: Season,
		direction: String,
		cursor: String?
	): EpisodePage {
		val answer = api.query(ZDF_EPISODES_QUERY, "smartCollectionByCanonical", ZdfSeries::class.java) {
			mapOf(
				"canonical" to canonical,
				"seasonIndex" to season.key.toInt(),
				"first" to EPISODES_PER_PAGE,
				"after" to cursor,
				"direction" to direction
			)
		}
		val page = answer.seasons?.nodes?.firstOrNull()?.episodes
			?: throw IOException("ZDF season has no episodes.")
		val episodes = toEpisodes(page.nodes.orEmpty())
		val hasNextPage = page.pageInfo?.hasNextPage == true && page.pageInfo.endCursor != null

		return EpisodePage(
			episodes = episodes,
			nextPage = if (hasNextPage) "$direction ${page.pageInfo?.endCursor}" else null,
			// the order is the one we asked for
			isRunningShow = isRunningShow(season.title, episodes, isSourceOrder = false)
		)
	}
}

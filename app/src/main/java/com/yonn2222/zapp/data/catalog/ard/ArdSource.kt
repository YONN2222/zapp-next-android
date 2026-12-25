package com.yonn2222.zapp.data.catalog.ard

import com.yonn2222.zapp.data.catalog.Broadcaster
import com.yonn2222.zapp.data.catalog.CURRENT_TOPICS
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
import com.yonn2222.zapp.data.catalog.completeSeason
import com.yonn2222.zapp.data.catalog.isRunningShow
import com.yonn2222.zapp.data.catalog.loadEach
import com.yonn2222.zapp.data.catalog.loadOrError
import com.yonn2222.zapp.data.library.MediathekShow
import com.yonn2222.zapp.data.network.loadJson
import java.io.IOException
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient

private const val GATEWAY = "https://api.ardmediathek.de/page-gateway"

private const val ITEMS_PER_ROW = 24

/** ARD can list the exact title far behind others, see [TITLE_SEARCH]. */
private const val ITEMS_PER_SEARCH = 100

/** The normal search has some films only at place 300 for their exact title, this one nearly always first. */
private const val TITLE_SEARCH = "https://api.ardmediathek.de/search-system/search/vods/ard"

/** ARD Mediathek, see https://www.ardmediathek.de */
class ArdSource(private val httpClient: OkHttpClient, private val rowGroups: RowGroups) : CatalogSource {

	override val broadcaster = Broadcaster.Ard

	override suspend fun loadPage(page: CatalogPage): List<CatalogRow> = loadRows(page) { true }

	/** Every row is a request of its own. */
	override suspend fun loadHome(groups: Set<String>): List<CatalogRow> = loadRows(CatalogPage.Home) { widget ->
		(rowGroups.groupOf(widget.title.orEmpty(), widget.id.orEmpty()) ?: CURRENT_TOPICS) in groups
	}

	private suspend fun loadRows(page: CatalogPage, isWanted: (ArdWidget) -> Boolean): List<CatalogRow> {
		val path = when (page) {
			CatalogPage.Home -> "ard/home"
			CatalogPage.Series -> "ard/editorial/serien"
			CatalogPage.Films -> "ard/editorial/filme"
			CatalogPage.Documentaries -> "ard/editorial/dokus"
			CatalogPage.Kids -> "kika/home"
		}

		// without embedded rows the answer is small, only the shown rows are loaded then
		val url = "$GATEWAY/pages/$path?embedded=false".toHttpUrl()
		val (stages, rows) = rowWidgets(load(url, ArdPage::class.java)).partition { it.type == "stage" }
		val selectedRows = rowGroups.select(
			rows, { it.title.orEmpty() }, { it.id.orEmpty() }, isKidsPage = page == CatalogPage.Kids
		)

		return loadEach(stages + selectedRows.filter(isWanted)) { loadRow(it) }.filter { it.items.isNotEmpty() }
	}

	/** The key is the address of the page. */
	override suspend fun loadRowPage(key: String): RowPage {
		val url = ardUrl(key) ?: throw IOException("Row has no address.")
		val widget = load(url, ArdWidget::class.java)

		return RowPage(toItems(widget.teasers), nextPageUrl(url, widget))
	}

	override suspend fun loadSeries(item: CatalogItem): SeriesDetails {
		// with embedded episodes the answer has several megabytes for long series
		val url = detailsUrl(item).newBuilder()
			.setQueryParameter("seasoned", "true")
			.setQueryParameter("embedded", "false")
			.build()
		val series = load(url, ArdPage::class.java)

		val seasons = seasonWidgets(series).map { widget ->
			val number = seasonNumber(widgetUrl(widget))
			val title = widget.title ?: number?.let { "Staffel $it" } ?: item.title

			Season(title, key = widgetUrl(widget).toString())
		}

		val detailedItem = item.copy(
			description = series.synopsis ?: item.description,
			channel = series.publicationService?.name?.let(::toChannel) ?: item.channel,
			landscapeImageUrl = landscapeImageUrl(series.image) ?: item.landscapeImageUrl
		)

		return SeriesDetails(detailedItem, seasons)
	}

	/** The key of a page is its number. */
	override suspend fun loadEpisodes(series: CatalogItem, season: Season, pageKey: String?): EpisodePage {
		val pageNumber = pageKey?.toInt() ?: 0
		val seasonUrl = ardUrl(season.key) ?: throw IOException("Season has no address.")
		val url = seasonUrl.newBuilder()
			.setQueryParameter("embedded", "true")
			.setQueryParameter("pageNumber", pageNumber.toString())
			.build()
		val widget = load(url, ArdWidget::class.java)
		val pageCount = pageCount(widget)

		if (pageCount <= 1) {
			val newestFirst = widget.teasers.orEmpty().sortedByDescending { it.broadcastedOn }
			return completeSeason(season.title, toEpisodes(newestFirst))
		}

		val episodes = toEpisodes(widget.teasers.orEmpty())
		val nextPage = (pageNumber + 1).takeIf { it < pageCount }?.toString()

		return EpisodePage(episodes, nextPage, isRunningShow(season.title, episodes, isSourceOrder = true))
	}

	override suspend fun loadVideo(item: CatalogItem): MediathekShow {
		val url = detailsUrl(item).newBuilder()
			.setQueryParameter("embedded", "true")
			.setQueryParameter("mcV6", "true")
			.build()

		return toShow(load(url, ArdPage::class.java), item)
	}

	/** The key of a page is its number. */
	override suspend fun search(
		query: String,
		onlyWithSubtitles: Boolean,
		pageKey: String?
	): SearchPage = coroutineScope {
		val pageNumber = pageKey?.toInt() ?: 0
		val titles = async { if (pageNumber == 0) loadTitles(query) else emptyList() }
		val answers = listOf("grouping", "vod")
			.map { type -> async { loadSearchPage(type, query, pageNumber) } }
			.awaitAll()

		SearchPage(
			results = toSearchResults(titles.await() + answers.flatMap { it.teasers.orEmpty() }, onlyWithSubtitles),
			nextPage = (pageNumber + 1).takeIf { it < answers.maxOf(::pageCount) }?.toString()
		)
	}

	/** Only adds to the other results, so a failure costs nothing else. */
	private suspend fun loadTitles(query: String): List<ArdTeaser> {
		val url = TITLE_SEARCH.toHttpUrl().newBuilder()
			.addQueryParameter("query", query)
			.addQueryParameter("pageNumber", "0")
			.addQueryParameter("pageSize", ITEMS_PER_ROW.toString())
			.addQueryParameter("platform", "MEDIA_THEK")
			.build()

		return loadOrError(url) { load(it, ArdWidget::class.java) }.getOrNull()?.teasers.orEmpty()
	}

	private suspend fun loadSearchPage(type: String, query: String, pageNumber: Int): ArdWidget {
		val url = "$GATEWAY/widgets/ard/search/$type".toHttpUrl().newBuilder()
			.addQueryParameter("searchString", query)
			.addQueryParameter("pageNumber", pageNumber.toString())
			.addQueryParameter("pageSize", ITEMS_PER_SEARCH.toString())
			.addQueryParameter("embedded", "true")
			.build()

		return load(url, ArdWidget::class.java)
	}

	private suspend fun loadRow(widget: ArdWidget): CatalogRow {
		val url = widgetUrl(widget).newBuilder()
			.setQueryParameter("embedded", "true")
			.setQueryParameter("pageNumber", "0")
			.setQueryParameter("pageSize", ITEMS_PER_ROW.toString())
			.build()
		val content = load(url, ArdWidget::class.java)

		return CatalogRow(
			id = widget.id.orEmpty(),
			title = widget.title.orEmpty(),
			items = toItems(content.teasers),
			isStage = widget.type == "stage",
			nextPage = nextPageUrl(url, content)
		)
	}

	private fun nextPageUrl(url: HttpUrl, widget: ArdWidget): String? {
		val nextNumber = url.queryParameter("pageNumber")!!.toInt() + 1

		return if (nextNumber < pageCount(widget)) {
			url.newBuilder().setQueryParameter("pageNumber", nextNumber.toString()).build().toString()
		} else {
			null
		}
	}

	private fun widgetUrl(widget: ArdWidget): HttpUrl {
		return ardUrl(widget.links?.self?.href) ?: throw IOException("Row has no address.")
	}

	/** Of the series of a stored video only the id is known. */
	private fun detailsUrl(item: CatalogItem): HttpUrl {
		val folder = if (item.kind == CatalogItemKind.Series) "grouping" else "item"

		return ardUrl(item.detailsUrl) ?: "$GATEWAY/pages/ard/$folder/${item.id}".toHttpUrl()
	}

	private suspend fun <T> load(url: HttpUrl, type: Class<T>): T = httpClient.loadJson(url.toString(), type)
}

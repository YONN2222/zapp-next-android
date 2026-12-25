package com.yonn2222.zapp.data.catalog.phoenix

import com.yonn2222.zapp.data.catalog.Broadcaster
import com.yonn2222.zapp.data.catalog.CatalogItem
import com.yonn2222.zapp.data.catalog.CatalogPage
import com.yonn2222.zapp.data.catalog.CatalogRow
import com.yonn2222.zapp.data.catalog.CatalogSource
import com.yonn2222.zapp.data.catalog.EpisodePage
import com.yonn2222.zapp.data.catalog.RowPage
import com.yonn2222.zapp.data.catalog.SearchPage
import com.yonn2222.zapp.data.catalog.Season
import com.yonn2222.zapp.data.catalog.SeriesDetails
import com.yonn2222.zapp.data.catalog.checkCountry
import com.yonn2222.zapp.data.catalog.shortRow
import com.yonn2222.zapp.data.catalog.zdf.ZdfPtmd
import com.yonn2222.zapp.data.catalog.zdf.isLimitedToCountries
import com.yonn2222.zapp.data.library.MediathekShow
import com.yonn2222.zapp.data.network.loadJson
import java.io.IOException
import okhttp3.OkHttpClient
import org.joda.time.DateTime

const val PHOENIX_WEBSITE = "https://www.phoenix.de"

/** The show that collects all single documentaries. */
private const val DOCUMENTARIES_ID = "121583"

private val NO_LETTERS_OR_DIGITS = Regex("[^\\p{L}\\p{N}]+")

/** phoenix, read from the public JSON of its website. It has no series or films. */
class PhoenixSource(private val httpClient: OkHttpClient) : CatalogSource {

	override val broadcaster = Broadcaster.Phoenix

	override suspend fun loadPage(page: CatalogPage): List<CatalogRow> {
		return when (page) {
			CatalogPage.Home -> loadRows("Sendungen bei phoenix") { true }
			CatalogPage.Documentaries -> loadRows("Doku-Reihen bei phoenix") { it.type == "Dokumentationen" }
			CatalogPage.Series, CatalogPage.Films, CatalogPage.Kids -> emptyList()
		}
	}

	override suspend fun loadRowPage(key: String) = RowPage(emptyList(), nextPage = null)

	override suspend fun loadSeries(item: CatalogItem): SeriesDetails {
		val page = loadContent("/response/id/${item.id}")
		val description = page.meta?.description?.ifEmpty { null }

		return SeriesDetails(
			item = item.copy(description = description ?: item.description),
			seasons = listOf(Season(item.title, key = item.id, firstPage = page.toEpisodePage()))
		)
	}

	/** The key of a page is its path, the first one is part of the series answer. */
	override suspend fun loadEpisodes(series: CatalogItem, season: Season, pageKey: String?): EpisodePage {
		return loadContent(pageKey ?: throw IOException("Season has no episodes.")).toEpisodePage()
	}

	override suspend fun loadVideo(item: CatalogItem): MediathekShow {
		val article = httpClient.loadJson("$PHOENIX_WEBSITE/response/id/${item.id}", PhoenixArticle::class.java)
		val videoUrl = "$PHOENIX_WEBSITE/php/mediaplayer/data/beitrags_details.php?id=${article.videoId()}"
		val video = httpClient.loadJson(videoUrl, PhoenixVideo::class.java)
		val ptmdUrl = video.mainVideoContent?.target?.ptmdTemplate?.replace("{playerId}", "ngplayer_2_3")
			?: throw IOException("Video has no stream.")

		val ptmd = httpClient.loadJson(ptmdUrl, ZdfPtmd::class.java)
		ptmd.checkAge(DateTime.now())
		val show = video.toShow(ptmd)

		if (ptmd.isLimitedToCountries) {
			show.hlsUrl?.let { httpClient.checkCountry(it) }
		}
		return show
	}

	/** The key of a page is its path. The answers do not tell whether there are subtitles. */
	override suspend fun search(query: String, onlyWithSubtitles: Boolean, pageKey: String?): SearchPage {
		// the server refuses punctuation and spaces
		val words = query.split(NO_LETTERS_OR_DIGITS).filter { it.isNotEmpty() }

		if (onlyWithSubtitles || words.isEmpty()) {
			return SearchPage(emptyList(), nextPage = null)
		}

		val firstPage = "/response/template/suche_select_json/term/${words.joinToString("+")}/sort/online"
		return loadContent(pageKey ?: firstPage).toSearchPage()
	}

	private suspend fun loadRows(showsTitle: String, isWanted: (PhoenixTeaser) -> Boolean): List<CatalogRow> {
		val documentaries = loadContent("/response/id/$DOCUMENTARIES_ID").content?.items.orEmpty()
		val shows = loadContent("/response/template/sendungseite_overview_json").content?.items.orEmpty()
			.filter { it.showId != DOCUMENTARIES_ID && isWanted(it) }

		return listOf(
			shortRow("documentaries", "Dokumentationen bei phoenix", documentaries.mapNotNull { it.toVideoItem() }),
			shortRow("shows", showsTitle, shows.mapNotNull { it.toShowItem() })
		)
	}

	/** @param path starts with a slash */
	private suspend fun loadContent(path: String): PhoenixPage {
		return httpClient.loadJson(PHOENIX_WEBSITE + path, PhoenixPage::class.java)
	}
}

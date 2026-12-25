package com.yonn2222.zapp.data.catalog.orf

import com.yonn2222.zapp.data.catalog.Broadcaster
import com.yonn2222.zapp.data.catalog.CatalogItem
import com.yonn2222.zapp.data.catalog.CatalogPage
import com.yonn2222.zapp.data.catalog.CatalogRow
import com.yonn2222.zapp.data.catalog.CatalogSource
import com.yonn2222.zapp.data.catalog.EpisodePage
import com.yonn2222.zapp.data.catalog.GeoBlockedException
import com.yonn2222.zapp.data.catalog.RowPage
import com.yonn2222.zapp.data.catalog.SearchPage
import com.yonn2222.zapp.data.catalog.Season
import com.yonn2222.zapp.data.catalog.SeriesDetails
import com.yonn2222.zapp.data.catalog.shortRow
import com.yonn2222.zapp.data.library.MediathekShow
import com.yonn2222.zapp.data.network.loadText
import com.yonn2222.zapp.data.search.api.IMediathekApiService
import com.yonn2222.zapp.data.search.api.request.MediathekChannel
import com.yonn2222.zapp.data.search.api.request.QueryRequest
import java.io.IOException
import java.util.Locale
import okhttp3.OkHttpClient
import okhttp3.Request

private const val WEBSITE = "https://on.orf.at"

/** ORF ON, read from its public web pages. The login data inside them is never used. */
class OrfSource(
	private val httpClient: OkHttpClient,
	private val mediathekApi: IMediathekApiService,
	/** Null if nobody knows. */
	private val currentCountry: suspend () -> String?
) : CatalogSource {

	override val broadcaster = Broadcaster.Orf

	override suspend fun loadPage(page: CatalogPage): List<CatalogRow> {
		return when (page) {
			CatalogPage.Home -> loadPageData("").toHomeRows(isInAustria())
			CatalogPage.Series -> loadCategory("13776494", "Serien bei ORF")
			CatalogPage.Films -> loadCategory("2703833", "Filme bei ORF")
			CatalogPage.Documentaries -> loadCategory("1173", "Reportagen und Dokus bei ORF")
			CatalogPage.Kids -> emptyList()
		}
	}

	override suspend fun loadRowPage(key: String) = RowPage(emptyList(), nextPage = null)

	override suspend fun loadSeries(item: CatalogItem): SeriesDetails {
		return loadPageData("sendereihe/${item.id}").toSeriesDetails(item, isInAustria())
	}

	/** All episodes are part of the series answer. */
	override suspend fun loadEpisodes(series: CatalogItem, season: Season, pageKey: String?): EpisodePage {
		throw IOException("Season has no more episodes.")
	}

	override suspend fun loadVideo(item: CatalogItem): MediathekShow {
		val video = loadPageData("video/${item.id}").entryWith("sources") ?: throw IOException("Page has no video.")
		val show = video.toShow(item.id)

		if (video.allowedCountry == ONLY_AUSTRIA) {
			checkCountry(show.videoUrl)
		}
		return show
	}

	/** The search of the website needs its login data, so MediathekViewWeb is asked for its videos. */
	override suspend fun search(query: String, onlyWithSubtitles: Boolean, pageKey: String?): SearchPage {
		val request = QueryRequest().setChannels(listOf(MediathekChannel.Orf)).setQueryString(query)
		request.sortBy = null
		val isInAustria = isInAustria()
		val results = mediathekApi.listShows(request).result?.results.orEmpty()
			.filter { !onlyWithSubtitles || it.hasSubtitle }
			.mapNotNull { toSearchResult(it, isInAustria) }

		return SearchPage(results, nextPage = null)
	}

	private suspend fun isInAustria(): Boolean = (currentCountry() ?: Locale.getDefault().country) == "AT"

	private suspend fun loadCategory(id: String, title: String): List<CatalogRow> {
		return listOf(shortRow(id, title, loadPageData("kategorie/$id").toSeriesItems()))
	}

	private suspend fun loadPageData(path: String) = OrfPageData(loadText("$WEBSITE/$path"))

	/**
	 * Outside of Austria the server answers with a clip that says so instead of an error.
	 * Its playlist is the only one without a resolution.
	 */
	private suspend fun checkCountry(streamUrl: String) {
		if ("RESOLUTION=" !in loadText(streamUrl)) {
			throw GeoBlockedException()
		}
	}

	private suspend fun loadText(url: String): String {
		return httpClient.loadText(Request.Builder().url(url).build())
	}
}

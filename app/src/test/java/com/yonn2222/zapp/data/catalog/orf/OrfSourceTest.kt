package com.yonn2222.zapp.data.catalog.orf

import com.google.gson.Gson
import com.google.gson.JsonArray
import com.yonn2222.zapp.data.catalog.AgeBlockedException
import com.yonn2222.zapp.data.catalog.Broadcaster
import com.yonn2222.zapp.data.catalog.CatalogItem
import com.yonn2222.zapp.data.catalog.CatalogItemKind
import com.yonn2222.zapp.data.catalog.CatalogPage
import com.yonn2222.zapp.data.catalog.GeoBlockedException
import com.yonn2222.zapp.data.catalog.catalogFixture
import com.yonn2222.zapp.data.catalog.clientWithAnswers
import com.yonn2222.zapp.data.library.MediathekShow
import com.yonn2222.zapp.data.search.api.IMediathekApiService
import com.yonn2222.zapp.data.search.api.request.QueryRequest
import com.yonn2222.zapp.data.search.api.result.MediathekAnswer
import com.yonn2222.zapp.data.search.api.result.MediathekAnswerResult
import com.yonn2222.zapp.data.search.api.result.QueryInfoResult
import java.io.IOException
import kotlinx.coroutines.runBlocking
import org.joda.time.DateTime
import org.joda.time.LocalTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Test

private const val STREAM_URL = "https://stream.test/charite_QXA.mp4/playlist.m3u8"
private const val PLAYLIST = "#EXTM3U\n#EXT-X-STREAM-INF:BANDWIDTH=375000,RESOLUTION=512x288\nlow.m3u8"
private const val PLACEHOLDER_PLAYLIST = "#EXTM3U\n#EXT-X-STREAM-INF:BANDWIDTH=1800000\nchunk.m3u8"

private fun page(name: String) = catalogFixture("orf/$name", "html")

/** @param answers by the end of the address */
private fun source(
	vararg answers: Pair<String, String>,
	country: String = "AT",
	shows: List<MediathekShow> = emptyList()
) = OrfSource(
	clientWithAnswers(*answers),
	object : IMediathekApiService {
		override suspend fun listShows(queryRequest: QueryRequest) =
			MediathekAnswer(result = MediathekAnswerResult(shows, QueryInfoResult(0)))
	}
) { country }

class OrfSourceTest {

	private val video = CatalogItem("14352908", Broadcaster.Orf, CatalogItemKind.Video, "Video")

	@Test
	fun homeHasTwoRowsWithPlayableVideosInTheOrderOfTheWebsite() = runBlocking {
		val rows = source("https://on.orf.at/" to page("orf-home")).loadPage(CatalogPage.Home)

		assertEquals(listOf("Film-Empfehlungen", "Unsere besten Serien"), rows.map { it.title })
		assertEquals(listOf("13869361", "13870123"), rows.map { it.id })
		val film = rows.first().items.single()
		assertEquals("14352761", film.id)
		assertEquals(5400, film.durationSeconds)
		assertEquals("https://images.test/wide.jpg", film.landscapeImageUrl)
		assertNull("placeholder poster", film.portraitImageUrl)
	}

	@Test
	fun searchFindsVideosWithAPageThatPlayHere() = runBlocking {
		fun show(title: String, page: String = "14352908/x", folder: String = "cms-worldwide") = MediathekShow(
			apiId = "1", topic = "Universum", title = title, channel = "ORF", duration = "3000",
			websiteUrl = "https://on.orf.at/video/$page", videoUrl = "https://apasfiis.sf.apa.at/$folder/a.mp4"
		)
		val shows = listOf(
			show("Die Alpen"), show("AD | Die Alpen"), show("Die Alpen (ÖGS)"), show("Ohne Seite", page = "live"),
			show("Nur hier", page = "7/y", folder = "cms-austria")
		)

		val abroad = source(country = "DE", shows = shows).search("alpen").results.map { it.item }
		val inAustria = source(country = "AT", shows = shows).search("alpen").results.map { it.item.id }

		assertEquals(listOf("orf:14352908"), abroad.map { it.libraryId })
		assertEquals("Universum", abroad.single().subtitle)
		assertEquals(listOf("14352908", "7"), inAustria)
	}

	@Test
	fun videosOnlyForAustriaAreLeftOutElsewhere() = runBlocking {
		// objects only hold the positions of their values
		val table = page("orf-home").substringAfter("__NUXT_DATA__\">").substringBefore("</script>")
		val position = Gson().fromJson(table, JsonArray::class.java).size()
		val limitedTable = table.trim().removeSuffix("]").replace("\"video_type\"", "\"right\":$position,\"video_type\"") + ",\"austria\"]"
		val page = page("orf-home").replace(table, limitedTable)

		assertEquals(2, source("https://on.orf.at/" to page).loadPage(CatalogPage.Home).size)
		assertEquals(0, source("https://on.orf.at/" to page, country = "DE").loadPage(CatalogPage.Home).size)
	}

	@Test
	fun categoryOpensFilmsDirectly() = runBlocking {
		val orf = source("/kategorie/2703833" to page("orf-category"))

		val items = orf.loadPage(CatalogPage.Films).single().items

		assertEquals(listOf("13898856", "14349525"), items.map { it.id })
		assertEquals(listOf(CatalogItemKind.Series, CatalogItemKind.Video), items.map { it.kind })
		assertEquals("https://images.test/poster.jpg", items.first().portraitImageUrl)
	}

	@Test
	fun episodesAreSortedWithoutTrailersAndAudioDescription() = runBlocking {
		val series = CatalogItem("13888265", Broadcaster.Orf, CatalogItemKind.Series, "Charité")
		val orf = source("/sendereihe/13888265" to page("orf-series"))

		val details = orf.loadSeries(series)
		val episodes = details.seasons.single().firstPage!!.episodes

		assertEquals("Serie rund um das Krankenhaus", details.item.description)
		assertEquals("Charité 1831", details.seasons.single().title)
		assertEquals(listOf(1, 2), episodes.map { it.number })
		assertEquals(listOf("14352908", "14352909"), episodes.map { it.item.id })
		assertEquals(DateTime.parse("2027-01-21T20:15:07+01:00").millis, episodes.first().availableUntil?.millis)
	}

	@Test
	fun videoPlaysTheAdaptiveStream() = runBlocking {
		val show = source("/video/14352908" to page("orf-video"), STREAM_URL to PLAYLIST).loadVideo(video)

		assertEquals("Charité 1831", show.topic)
		assertEquals("Charité 1831 (1/4): Wiedersehen", show.title)
		assertEquals("2669", show.duration)
		assertEquals(1_797_966_907, show.timestamp)
		assertEquals(STREAM_URL, show.hlsUrl)
	}

	@Test
	fun placeholderClipMeansOtherCountry() {
		val orf = source("/video/14352908" to page("orf-video"), STREAM_URL to PLACEHOLDER_PLAYLIST)

		assertThrows(GeoBlockedException::class.java) { runBlocking { orf.loadVideo(video) } }
	}

	@Test
	fun ageBlockNamesTheStartTime() {
		val orf = source("/video/14352908" to page("orf-video-youth"))

		val error = assertThrows(AgeBlockedException::class.java) { runBlocking { orf.loadVideo(video) } }

		assertEquals(LocalTime(20, 0), error.availableFrom)
	}

	@Test
	fun pageWithoutDataIsAnError() {
		val orf = source("https://on.orf.at/" to "<html></html>")

		assertThrows(IOException::class.java) { runBlocking { orf.loadPage(CatalogPage.Home) } }
	}
}

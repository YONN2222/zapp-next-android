package com.yonn2222.zapp.data.catalog.phoenix

import com.google.gson.Gson
import com.yonn2222.zapp.data.catalog.AgeBlockedException
import com.yonn2222.zapp.data.catalog.Broadcaster
import com.yonn2222.zapp.data.catalog.CatalogItem
import com.yonn2222.zapp.data.catalog.CatalogItemKind
import com.yonn2222.zapp.data.catalog.CatalogPage
import com.yonn2222.zapp.data.catalog.FakeAnswer
import com.yonn2222.zapp.data.catalog.GeoBlockedException
import com.yonn2222.zapp.data.catalog.catalogFixture
import com.yonn2222.zapp.data.catalog.clientWithAnswers
import com.yonn2222.zapp.data.catalog.fakeHttpClient
import com.yonn2222.zapp.data.catalog.zdf.ZdfPtmd
import kotlinx.coroutines.runBlocking
import org.joda.time.DateTime
import org.joda.time.LocalTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Test

private fun fixture(name: String) = catalogFixture("phoenix/phoenix-$name")

/** @param answers by the end of the address */
private fun source(vararg answers: Pair<String, String>) = PhoenixSource(clientWithAnswers(*answers))

class PhoenixSourceTest {

	private val video = CatalogItem("3071868", Broadcaster.Phoenix, CatalogItemKind.Video, "Video")
	private val series = CatalogItem("2076355", Broadcaster.Phoenix, CatalogItemKind.Series, "Alles, was Recht ist")

	@Test
	fun homeHasDocumentariesAndShows() = runBlocking {
		val (documentaries, shows) = pages().loadPage(CatalogPage.Home)

		val film = documentaries.items.single()
		assertEquals("3071868", film.id)
		assertEquals("Gaddafi", film.title)
		assertEquals("Despoten", film.subtitle)
		assertEquals("https://www.phoenix.de/sixcms/a%20b.jpg", film.landscapeImageUrl)
		assertEquals(listOf("2076355", "140752"), shows.items.map { it.id })
		assertEquals(CatalogItemKind.Series, shows.items.first().kind)
	}

	@Test
	fun documentariesPageLeavesOutOtherShows() = runBlocking {
		val rows = pages().loadPage(CatalogPage.Documentaries)

		assertEquals(listOf("2076355"), rows.last().items.map { it.id })
	}

	@Test
	fun seriesIsLoadedPageByPage() = runBlocking {
		val older = """{"content":{"items":[{"link":"/x-a-1.html","titel":"Show","subtitel":"Old","inhalt_video":true}],
			"next_url":""}}"""
		val phoenix = source("/response/id/2076355" to fixture("show"), "/response/id/2076355/skip/25" to older)

		val details = phoenix.loadSeries(series)
		val season = details.seasons.single()
		val nextPage = phoenix.loadEpisodes(series, season, season.firstPage!!.nextPage)

		assertEquals("Juristische Fragen", details.item.description)
		assertEquals(listOf("Die Sexarbeit", "Die Drogen"), season.firstPage.episodes.map { it.item.title })
		assertEquals(listOf("Old"), nextPage.episodes.map { it.item.title })
		assertNull(nextPage.nextPage)
	}

	@Test
	fun videoHasStreamAndFiles() = runBlocking {
		val show = source(*videoAnswers(fixture("ptmd"))).loadVideo(video)

		assertEquals("Dokumentationen", show.topic)
		assertEquals("Libyens Herrscher", show.title)
		assertEquals("phoenix", show.channel)
		assertEquals("2585", show.duration)
		assertEquals("https://stream.test/master.m3u8", show.hlsUrl)
		assertEquals("https://files.test/808.mp4", show.videoUrl)
	}

	@Test
	fun refusedStreamOfALimitedVideoMeansOtherCountry() {
		val answers = videoAnswers(fixture("ptmd").replace("\"none\"", "\"de\""))
		val client = fakeHttpClient { request ->
			val answer = answers.find { (address, _) -> request.url.toString().endsWith(address) }
			if (answer == null) FakeAnswer(403) else FakeAnswer(200, answer.second)
		}

		assertThrows(GeoBlockedException::class.java) { runBlocking { PhoenixSource(client).loadVideo(video) } }
	}

	@Test
	fun ratedVideoIsBlockedDuringTheDay() {
		val ptmd = Gson().fromJson("""{"attributes":{"fsk":{"value":"fsk16"}}}""", ZdfPtmd::class.java)

		val error = assertThrows(AgeBlockedException::class.java) {
			ptmd.checkAge(DateTime.parse("2026-12-23T21:59:00+01:00"))
		}
		assertEquals(LocalTime(22, 0), error.availableFrom)
		ptmd.checkAge(DateTime.parse("2026-12-23T22:00:00+01:00"))
		ptmd.checkAge(DateTime.parse("2026-12-23T05:59:00+01:00"))
	}

	@Test
	fun searchJoinsTheWordsAndOnlyFindsVideos() = runBlocking {
		val page = source("/term/m%C3%BCller+despoten/sort/online" to fixture("search")).search("müller: despoten?")

		val result = page.results.single()
		assertEquals("3071868", result.item.id)
		assertEquals(DateTime.parse("2025-01-13T12:45:00+01:00").millis, result.publishedAt?.millis)
	}

	@Test
	fun nextSearchPageHasNoSpaces() = runBlocking {
		val answer = """{"content":{"items":[],"next":"/term/der tag/skip/25"}}"""

		assertEquals("/term/der+tag/skip/25", source("/term/der+tag/sort/online" to answer).search("der tag").nextPage)
	}

	private fun pages() = source(
		"/response/id/121583" to fixture("documentaries"),
		"/sendungseite_overview_json" to fixture("shows")
	)

	private fun videoAnswers(ptmd: String) = arrayOf(
		"/response/id/3071868" to fixture("article"),
		"/beitrags_details.php?id=4494027" to fixture("video"),
		"/tmd/2/ngplayer_2_3/vod/ptmd/phoenix/clip" to ptmd
	)
}

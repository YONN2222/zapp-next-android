package com.yonn2222.zapp.data.catalog.zdf

import com.yonn2222.zapp.data.catalog.Broadcaster
import com.yonn2222.zapp.data.catalog.CatalogItem
import com.yonn2222.zapp.data.catalog.CatalogItemKind
import com.yonn2222.zapp.data.catalog.CatalogPage
import com.yonn2222.zapp.data.catalog.FakeAnswer
import com.yonn2222.zapp.data.catalog.GeoBlockedException
import com.yonn2222.zapp.data.catalog.Season
import com.yonn2222.zapp.data.catalog.fakeHttpClient
import com.yonn2222.zapp.data.catalog.testRowGroups
import com.yonn2222.zapp.data.network.HttpStatusException
import java.io.IOException
import java.util.concurrent.CopyOnWriteArrayList
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.runTest
import okhttp3.Request
import okio.Buffer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class ZdfSourceTest {

	private val requests = CopyOnWriteArrayList<Request>()
	private var answer: (Request) -> Pair<Int, String> = { 200 to fixture("search") }
	private var homePage: () -> String = { homeHtml() }

	private val source = ZdfSource(
		fakeHttpClient { request ->
			requests.add(request)
			val (code, body) = if (request.url.host == "www.zdf.de") 200 to homePage() else answer(request)

			FakeAnswer(code, body)
		},
		testRowGroups
	)

	private val homePageLoads
		get() = requests.count { it.url.host == "www.zdf.de" }

	@Test
	fun sessionIsReadFromEscapedHomePage() {
		val session = parseZdfSession(homeHtml())

		assertEquals("made-up-api-token", session.apiToken)
		assertEquals("made-up-video-token", session.videoToken)
		assertEquals("ffw-mt-web-00000000", session.appId)
		assertEquals("zdf-web-00000000", session.webAppId)
		assertEquals("ngplayer_2_5", session.playerId)
		assertEquals("made-up-startseite", session.homeCanonical)
		assertEquals(2999, session.expiresAt.year)
		assertThrows(IOException::class.java) { parseZdfSession("<html></html>") }
	}

	@Test
	fun sessionIsLoadedOnceForRequestsAtTheSameTime() = runTest {
		(1..5).map { async { source.search("a") } }.awaitAll()

		assertEquals(1, homePageLoads)
	}

	@Test
	fun expiredSessionIsLoadedAgain() = runTest {
		homePage = { homeHtml(expiresAt = "2000-01-01T00:00:00Z") }

		source.search("a")
		source.search("b")

		assertEquals(2, homePageLoads)
	}

	@Test
	fun rejectedSessionIsLoadedAgain() = runTest {
		var token = "made-up-old"
		homePage = { homeHtml(token) }
		answer = { request ->
			if (request.header("api-auth") == "Bearer made-up-old") {
				token = "made-up-new"
				403 to ""
			} else {
				200 to fixture("search")
			}
		}

		assertEquals(2, source.search("a").results.size)
		assertEquals(2, homePageLoads)
	}

	@Test
	fun secondRejectionIsThrown() {
		answer = { 401 to "" }

		assertThrows(HttpStatusException::class.java) {
			runTest { source.search("a") }
		}
		assertEquals(2, homePageLoads)
	}

	@Test
	fun searchGoesOnBehindThePreviousPage() = runTest {
		answer = { 200 to """{"data":{"searchDocuments":{"pageInfo":{"hasNextPage":true,"endCursor":"MjQ"}}}}""" }

		val nextPage = source.search("a").nextPage
		source.search("a", onlyWithSubtitles = true, pageKey = nextPage)

		assertTrue(body(requests.last()).contains(""""after":"MjQ""""))
		assertTrue(body(requests.last()).contains(""""language":["UT"]"""))
	}

	@Test
	fun failingCategoryRowDoesNotFailThePage() = runTest {
		answer = { request ->
			if (body(request).contains("genre-10019")) 500 to "" else 200 to fixture("category-serien")
		}

		val rows = source.loadPage(CatalogPage.Series)

		assertEquals(listOf("Neu verfügbar", "Thriller"), rows.map { it.title })
		assertEquals(3, rows[0].items.size)
	}

	@Test
	fun categoryFailsIfAllRowsFail() {
		answer = { request ->
			if (body(request).contains("\"tabId\"")) 500 to "" else 200 to fixture("category-serien")
		}

		assertThrows(IOException::class.java) {
			runTest { source.loadPage(CatalogPage.Films) }
		}
	}

	@Test
	fun seriesOnlyLoadsItsSeasons() = runTest {
		answer = {
			200 to """{"data":{"smartCollectionByCanonical":{
				"seasonList":{"nodes":[{"number":39,"title":"Staffel 39"},{"number":37}]}}}}"""
		}

		val series = source.loadSeries(CatalogItem("s", Broadcaster.Zdf, CatalogItemKind.Series, "S"))

		assertEquals(listOf(Season("Staffel 39", "0"), Season("Staffel 37", "1")), series.seasons)
	}

	@Test
	fun shortSeasonIsAscendingAndYearNewestFirst() = runTest {
		answer = { 200 to episodes(hasNextPage = false, 2, 1) }

		assertEquals(listOf(1, 2), loadNumbers("Staffel 1", pageKey = null))
		assertEquals(listOf(2, 1), loadNumbers("2026", pageKey = null))
	}

	@Test
	fun longSeasonIsAskedForInAscendingOrder() = runTest {
		answer = { request ->
			val isAscending = body(request).contains("\"direction\":\"ASC\"")
			200 to if (isAscending) episodes(true, 1, 2) else episodes(true, 60, 59)
		}
		val series = CatalogItem("s", Broadcaster.Zdf, CatalogItemKind.Series, "S")

		val page = source.loadEpisodes(series, Season("Staffel 1", "3"), pageKey = null)
		val nextPage = source.loadEpisodes(series, Season("Staffel 1", "3"), page.nextPage)

		assertEquals(listOf(1, 2), page.episodes.map { it.number })
		assertEquals(listOf(1, 2), nextPage.episodes.map { it.number })
		assertEquals(true, body(requests.last()).contains("\"after\":\"next\""))
		assertEquals(true, body(requests.last()).contains("\"seasonIndex\":3"))
		// the newest episodes of a year are already in the right order
		assertEquals(listOf(60, 59), loadNumbers("2026", pageKey = null))
	}

	private suspend fun loadNumbers(seasonTitle: String, pageKey: String?): List<Int?> {
		val series = CatalogItem("s", Broadcaster.Zdf, CatalogItemKind.Series, "S")
		return source.loadEpisodes(series, Season(seasonTitle, "0"), pageKey).episodes.map { it.number }
	}

	private fun episodes(hasNextPage: Boolean, vararg numbers: Int): String {
		val videos = numbers.joinToString(",") {
			"""{"canonical":"$it","title":"$it","episodeInfo":{"episodeNumber":$it}}"""
		}
		return """{"data":{"smartCollectionByCanonical":{"seasons":{"nodes":[{"episodes":{
			"pageInfo":{"hasNextPage":$hasNextPage,"endCursor":"next"},"nodes":[$videos]}}]}}}}"""
	}

	@Test
	fun limitedVideoIsGeoBlockedIfTheStreamIsRefused() = runTest {
		var streamStatus = 403
		answer = { request ->
			when {
				request.url.host != "api.zdf.de" -> streamStatus to "#EXTM3U"
				request.url.encodedPath == "/graphql" -> 200 to fixture("video")
				else -> 200 to fixture("ptmd-vod")
					.replace(Regex("(\"geoLocation\":[^}]*\"value\": )\"none\""), "$1\"dach\"")
			}
		}
		val item = CatalogItem("v", Broadcaster.Zdf, CatalogItemKind.Video, "V")

		assertThrows(GeoBlockedException::class.java) { runBlocking { source.loadVideo(item) } }
		assertEquals(null, requests.last().header("api-auth"))

		streamStatus = 200
		assertEquals("Bangkok", source.loadVideo(item).title)
	}

	@Test
	fun bothStreamAddressFormsGoToTheApiWithTheVideoToken() = runTest {
		val templates = listOf("/tmd/2/{playerId}/vod/ptmd/x/1", "/content/documents/x.json?profile=tmd")

		for (template in templates) {
			requests.clear()
			answer = { request ->
				if (request.url.encodedPath == "/graphql") {
					200 to """{"data":{"videoByCanonical":{"canonical":"v","title":"V",
						"currentMedia":{"nodes":[{"ptmdTemplate":"$template"}]}}}}"""
				} else {
					200 to fixture("ptmd-vod")
				}
			}

			source.loadVideo(CatalogItem("v", Broadcaster.Zdf, CatalogItemKind.Video, "V"))

			val ptmd = requests.last()
			assertEquals("https://api.zdf.de" + template.replace("{playerId}", "ngplayer_2_5"), ptmd.url.toString())
			assertEquals("Bearer made-up-video-token", ptmd.header("api-auth"))
		}
	}

	private fun body(request: Request): String {
		val buffer = Buffer()
		request.body!!.writeTo(buffer)
		return buffer.readUtf8()
	}
}

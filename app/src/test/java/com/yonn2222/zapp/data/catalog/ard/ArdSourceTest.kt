package com.yonn2222.zapp.data.catalog.ard

import com.yonn2222.zapp.data.catalog.Broadcaster
import com.yonn2222.zapp.data.catalog.CatalogItem
import com.yonn2222.zapp.data.catalog.CatalogItemKind
import com.yonn2222.zapp.data.catalog.CatalogPage
import com.yonn2222.zapp.data.catalog.EpisodePage
import com.yonn2222.zapp.data.catalog.FakeAnswer
import com.yonn2222.zapp.data.catalog.Season
import com.yonn2222.zapp.data.catalog.fakeHttpClient
import com.yonn2222.zapp.data.catalog.testRowGroups
import java.io.IOException
import java.util.concurrent.CopyOnWriteArrayList
import kotlinx.coroutines.runBlocking
import okhttp3.HttpUrl
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class ArdSourceTest {

	private val requests = CopyOnWriteArrayList<HttpUrl>()

	@Test
	fun aFailingRowDoesNotFailThePage() = runBlocking {
		val source = source { url ->
			when {
				"pages" in url.pathSegments -> fixtureText("ard-page-not-embedded")
				url.pathSegments.last().endsWith("3945748791191973508") -> fixtureText("ard-widget-page")
				else -> null
			}
		}

		val rows = source.loadPage(CatalogPage.Documentaries)

		assertEquals(listOf("Spannende Dokus und Reportagen"), rows.map { it.title })
		val rowRequest = requests.first { "widgets" in it.pathSegments }
		assertEquals("true", rowRequest.queryParameter("embedded"))
		assertEquals("24", rowRequest.queryParameter("pageSize"))
	}

	@Test
	fun thePageFailsIfAllRowsFail() {
		val source = source { url ->
			if ("pages" in url.pathSegments) fixtureText("ard-page-not-embedded") else null
		}

		assertThrows(IOException::class.java) {
			runBlocking { source.loadPage(CatalogPage.Documentaries) }
		}
	}

	@Test
	fun theWantedTitleCanBeFarBehind() = runBlocking {
		val titles = (1..60).map { "Flammen $it" }.toTypedArray()
		val source = source { url ->
			val count = url.queryParameter("pageSize")!!.toInt()
			if ("vod" in url.pathSegments) widget(60, *titles.take(count).map { episode(it, "2026-12-24T10:00:00Z") }.toTypedArray()) else widget(total = 0)
		}

		assertEquals(true, source.search("Flammen 44").results.any { it.item.title == "Flammen 44" })
	}

	@Test
	fun theSecondSearchAddsTheExactTitleOnceAndMayFail() = runBlocking {
		var hasTitles = true
		val source = source { url ->
			val pastor = episode("Der Hafenpastor", "2026-12-24T10:00:00Z")
			when {
				"search-system" in url.pathSegments -> if (hasTitles) widget(2, pastor, episode("Flammen", "2026-12-24T10:00:00Z")) else null
				"vod" in url.pathSegments -> widget(1, episode("Flammen", "2026-12-24T10:00:00Z"))
				else -> widget(total = 0)
			}
		}
		suspend fun titles() = source.search("Der Hafenpastor").results.map { it.item.title }

		assertEquals(listOf("Der Hafenpastor", "Flammen"), titles())
		hasTitles = false
		assertEquals(listOf("Flammen"), titles())
	}

	@Test
	fun searchGoesOnAsLongAsSeriesOrVideosHaveMorePages() = runBlocking {
		val source = source { url -> if ("vod" in url.pathSegments) widget(total = 100) else widget(total = 1) }

		assertEquals("1", source.search("a").nextPage)
		assertEquals(null, source.search("a", pageKey = "2").nextPage)
		// the search for titles only adds to the first page
		assertEquals(listOf("2", "2"), requests.takeLast(2).map { it.queryParameter("pageNumber") })
	}

	@Test
	fun seriesOnlyLoadsItsSeasons() = runBlocking {
		val source = source { fixtureText("ard-grouping-seasoned") }

		val series = source.loadSeries(seriesItem)

		assertEquals(listOf("Staffel 5"), series.seasons.map { it.title })
		assertEquals("true", requests.single().queryParameter("seasoned"))
		assertEquals("false", requests.single().queryParameter("embedded"))
	}

	@Test
	fun seriesOfAStoredVideoIsFoundByItsId() = runBlocking {
		val source = source { fixtureText("ard-grouping-seasoned") }

		source.loadSeries(seriesItem.copy(id = "abc", detailsUrl = null))

		assertEquals("/page-gateway/pages/ard/grouping/abc", requests.single().encodedPath)
	}

	@Test
	fun shortSeasonIsAscendingAndRunningShowNewestFirst() = runBlocking {
		val source = source {
			widget(total = 2, episode("Folge 2", "2026-01-02"), episode("Folge 1", "2026-01-01"))
		}
		val news = source {
			widget(total = 2, episode("Vom 1. Januar", "2026-01-01"), episode("Vom 2. Januar", "2026-01-02"))
		}

		assertEquals(listOf("Folge 1", "Folge 2"), titles(source.loadEpisodes(seriesItem, season, null)))
		assertEquals(listOf("Vom 2. Januar", "Vom 1. Januar"), titles(news.loadEpisodes(seriesItem, season, null)))
	}

	@Test
	fun longSeasonIsLoadedPageByPage() = runBlocking {
		val source = source { widget(total = 100, episode("Folge 1", "2026-01-01")) }

		val firstPage = source.loadEpisodes(seriesItem, season, pageKey = null)
		val lastPage = source.loadEpisodes(seriesItem, season, pageKey = "2")

		assertEquals("1", firstPage.nextPage)
		assertEquals(null, lastPage.nextPage)
		assertEquals(false, firstPage.isRunningShow)
		assertEquals(listOf("0", "2"), requests.map { it.queryParameter("pageNumber") })
	}

	@Test
	fun longListWithoutSeasonsIsARunningShowEvenWithNumbers() = runBlocking {
		val source = source { widget(total = 985, episode("Folge 4694", "2026-12-18"), episode("Folge 4693", "2026-12-17")) }
		val allEpisodes = Season("Sturm der Liebe", "https://api.ardmediathek.de/w?seasonNumber=")

		val page = source.loadEpisodes(seriesItem, allEpisodes, pageKey = null)

		assertEquals(listOf("Folge 4694", "Folge 4693"), titles(page))
		assertEquals(true, page.isRunningShow)
	}

	private val season = Season("Staffel 1", "https://api.ardmediathek.de/w?seasonNumber=1")

	private val seriesItem = CatalogItem(
		"abc", Broadcaster.Ard, CatalogItemKind.Series, "Serie",
		detailsUrl = "https://api.ardmediathek.de/grouping/abc?embedded=true"
	)

	private fun titles(page: EpisodePage) = page.episodes.map { it.item.title }

	private fun episode(title: String, date: String) =
		"""{"type":"ondemand","coreAssetType":"EPISODE","mediumTitle":"$title","broadcastedOn":"$date",
			"links":{"target":{"id":"$title","href":"https://api.ardmediathek.de/item/1"}}}"""

	private fun widget(total: Int, vararg episodes: String) =
		"""{"pagination":{"pageSize":48,"totalElements":$total},"teasers":[${episodes.joinToString(",")}]}"""

	/** @param answer body for an address, null lets the request fail */
	private fun source(answer: (HttpUrl) -> String?): ArdSource {
		return ArdSource(
			fakeHttpClient { request ->
				requests.add(request.url)
				answer(request.url)?.let { FakeAnswer(200, it) } ?: FakeAnswer(500)
			},
			testRowGroups
		)
	}
}

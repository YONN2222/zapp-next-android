package com.yonn2222.zapp.data.catalog.srf

import com.yonn2222.zapp.data.catalog.AgeBlockedException
import com.yonn2222.zapp.data.catalog.Broadcaster
import com.yonn2222.zapp.data.catalog.CatalogItem
import com.yonn2222.zapp.data.catalog.CatalogItemKind
import com.yonn2222.zapp.data.catalog.CatalogPage
import com.yonn2222.zapp.data.catalog.GeoBlockedException
import com.yonn2222.zapp.data.catalog.catalogFixture
import com.yonn2222.zapp.data.catalog.clientWithAnswers
import com.yonn2222.zapp.data.catalog.number
import kotlinx.coroutines.runBlocking
import org.joda.time.DateTime
import org.joda.time.LocalTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

/** @param answers by the end of the address */
private fun source(vararg answers: Pair<String, String>) = SrfSource(clientWithAnswers(*answers))

private fun item(id: String, kind: CatalogItemKind) = CatalogItem(id, Broadcaster.Srf, kind, "DOK")

class SrfSourceTest {

	@Test
	fun homeHasTwoRowsWithoutVariantsAndTrailers() = runBlocking {
		val list = catalogFixture("srf/srf-media-list")

		val rows = source(
			"/video/trending?pageSize=40" to list,
			"/video/latestEpisodes?pageSize=40" to list
		).loadPage(CatalogPage.Home)

		assertEquals(listOf("Beliebt bei SRF", "Neu bei SRF"), rows.map { it.title })
		assertEquals(listOf("love", "einstein"), rows.first().items.map { it.id })
		val film = rows.first().items.first()
		assertEquals("Film", film.subtitle)
		assertEquals(7754, film.durationSeconds)
		assertEquals(
			"https://il.srgssr.ch/images/?imageUrl=https%3A%2F%2Fimages.test%2Flove.png&format=jpg&width=480",
			film.landscapeImageUrl
		)
	}

	@Test
	fun categoriesAreTheShowsOfTheirTopicWithTheBiggestFirst() = runBlocking {
		val srf = source("/shows?onlyActiveShows=true" to catalogFixture("srf/srf-shows"))

		val documentaries = srf.loadPage(CatalogPage.Documentaries).single().items
		val series = srf.loadPage(CatalogPage.Series).single().items

		assertEquals(listOf("dok", "small"), documentaries.map { it.id })
		assertEquals(CatalogItemKind.Series, documentaries.first().kind)
		assertNotNull(documentaries.first().portraitImageUrl)
		assertNull("placeholder poster", series.single().portraitImageUrl)
	}

	@Test
	fun seasonsComeFromTheTitlesInAscendingOrder() = runBlocking {
		val srf = source("urn:srf:show:tv:chefin?pageSize=100" to catalogFixture("srf/srf-episodes"))

		val details = srf.loadSeries(item("chefin", CatalogItemKind.Series))

		assertEquals("Krimiserie aus München.", details.item.description)
		assertEquals(setOf(14, 15), details.seasons.map { it.number }.toSet())
		val season = details.seasons.single { it.title == "Staffel 14" }.firstPage!!
		assertEquals(listOf("Nachtgold", "Schwarzmond"), season.episodes.map { it.item.title })
		assertEquals(listOf(7, 8), season.episodes.map { it.number })
		assertEquals(DateTime.parse("2027-01-14T23:59:59+01:00").millis, season.episodes.last().availableUntil?.millis)
	}

	@Test
	fun showWithMorePagesStaysOneListWithTheNewestFirst() = runBlocking {
		val firstPage = """{"episodeList":[{"mediaList":[{"id":"b","type":"EPISODE","title":"B"}]}],
			"next":"https://srf.test/next=1"}"""
		val secondPage = """{"episodeList":[{"mediaList":[{"id":"a","type":"EPISODE","title":"A"}]}]}"""
		val srf = source("urn:srf:show:tv:dok?pageSize=100" to firstPage, "next=1" to secondPage)
		val series = item("dok", CatalogItemKind.Series)

		val season = srf.loadSeries(series).seasons.single()
		val nextPage = srf.loadEpisodes(series, season, season.firstPage!!.nextPage)

		assertTrue(season.firstPage.isRunningShow)
		assertEquals(listOf("a"), nextPage.episodes.map { it.item.id })
		assertNull(nextPage.nextPage)
	}

	@Test
	fun videoPrefersHdAndNeverUsesPlainHttp() = runBlocking {
		val srf = source("urn:srf:video:d78a9b3e.json" to catalogFixture("srf/srf-video"))

		val show = srf.loadVideo(item("d78a9b3e", CatalogItemKind.Video))

		assertEquals("Reporter", show.topic)
		assertEquals("2091", show.duration)
		assertEquals("https://stream.test/hd/master.m3u8", show.hlsUrl)
		assertEquals("https://files.test/q50.mp4", show.videoUrl)
		assertNull(show.videoUrlHd)
	}

	@Test
	fun blockedVideosTellWhy() {
		fun load(reason: String) = runBlocking {
			val answer = """{"chapterUrn":"a","chapterList":[{"urn":"a","blockReason":"$reason"}]}"""
			source("urn:srf:video:a.json" to answer).loadVideo(item("a", CatalogItemKind.Video))
		}

		assertThrows(GeoBlockedException::class.java) { load("GEOBLOCK") }
		val adults = assertThrows(AgeBlockedException::class.java) { load("AGERATING18") }
		assertEquals(LocalTime(23, 0), adults.availableFrom)
	}

	@Test
	fun searchFindsShowsWithoutVariants() = runBlocking {
		val srf = source("?q=a%2Bb&pageSize=24" to catalogFixture("srf/srf-search"))

		assertEquals(listOf("3b016ffc"), srf.search("a+b").results.map { it.item.id })
		assertTrue(srf.search("a+b", onlyWithSubtitles = true).results.isEmpty())
	}
}

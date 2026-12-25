package com.yonn2222.zapp.data.catalog.united

import android.app.Application
import com.yonn2222.zapp.BuildConfig
import com.yonn2222.zapp.data.catalog.Broadcaster.Ard
import com.yonn2222.zapp.data.catalog.Broadcaster.Arte
import com.yonn2222.zapp.data.catalog.CatalogItem
import com.yonn2222.zapp.data.catalog.CatalogItemKind
import com.yonn2222.zapp.data.catalog.CatalogRepository
import com.yonn2222.zapp.data.catalog.ChannelFilter
import com.yonn2222.zapp.data.catalog.Episode
import com.yonn2222.zapp.data.catalog.EpisodePage
import com.yonn2222.zapp.data.catalog.FakeCatalogSource
import com.yonn2222.zapp.data.catalog.GeoBlockedException
import com.yonn2222.zapp.data.catalog.HomeRowsFile
import com.yonn2222.zapp.data.catalog.ItemCache
import com.yonn2222.zapp.data.catalog.SearchResult
import com.yonn2222.zapp.data.catalog.Season
import com.yonn2222.zapp.data.catalog.everyChannel
import com.yonn2222.zapp.data.catalog.testChannelTable
import com.yonn2222.zapp.data.catalog.testListedVideos
import com.yonn2222.zapp.data.catalog.testRowGroups
import com.yonn2222.zapp.data.catalog.testUnitedCatalog
import com.yonn2222.zapp.data.settings.Setting
import java.io.File
import java.io.IOException
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class)
class UnitedCatalogTest {

	@get:Rule
	val temporaryFolder = TemporaryFolder()

	private val ard = FakeCatalogSource(Ard)
	private val arte = FakeCatalogSource(Arte)
	private val sources = listOf(ard, arte)
	private val catalog by lazy {
		CatalogRepository(sources, testRowGroups, HomeRowsFile(temporaryFolder.root), { everyChannel })
	}
	private val united by lazy { testUnitedCatalog(catalog, sources, temporaryFolder.root) }

	private fun film(source: FakeCatalogSource, id: String, title: String, seconds: Int) =
		CatalogItem(id, source.broadcaster, CatalogItemKind.Video, title, durationSeconds = seconds)

	private fun answer(source: FakeCatalogSource, vararg items: CatalogItem) {
		source.searchPages = listOf(items.map { SearchResult(it) })
	}

	@Test
	fun onlyTheSameFilmIsAnOfferAndItIsAskedOnce() = runBlocking {
		val film = film(ard, "1", "Der Fund", 5400)
		val same = film(arte, "2", "Der Fund (OV)", 5430)
		answer(arte, same, film(arte, "3", "Der Fund", 2700), film(arte, "4", "Der Funde", 5400))

		assertEquals(listOf(same), united.findOffers(film))

		arte.error = IOException()
		assertEquals(listOf(same), united.findOffers(film))
	}

	@Test
	fun childrenAndAdultsShareWhatIsKnownButNotTheAnswer() = runBlocking {
		var filter = ChannelFilter(testChannelTable, isForKids = true)
		val cache = ItemCache(File(temporaryFolder.root, "shared.json"))
		val shared = UnitedCatalog(catalog, sources, { filter }, cache, testListedVideos(catalog), Setting(emptyMap(), ::emptyMap) {})
		val film = film(ard, "1", "Der Fund", 5400)
		val other = film(arte, "2", "Der Fund", 5400)
		answer(arte, other)
		assertEquals(emptyList<CatalogItem>(), shared.findOffers(film))

		filter = everyChannel
		arte.error = IOException()
		assertEquals(listOf(other), shared.findOffers(film))
		shared.remember(listOf(film, other), film.title)
		assertEquals(listOf(film, other), shared.offersOf(film))

		filter = ChannelFilter(testChannelTable, isForKids = true)
		assertEquals(listOf(film), shared.offersOf(film))
	}

	@Test
	fun aFailedSearchIsAskedAgain() = runBlocking {
		val film = film(ard, "1", "Der Fund", 5400)
		arte.error = IOException()
		assertEquals(emptyList<CatalogItem>(), united.findOffers(film))

		arte.error = null
		answer(arte, film(arte, "2", "Der Fund", 5400))
		assertEquals(listOf("2"), united.findOffers(film).map { it.id })
	}

	@Test
	fun moreEpisodesComeEvenIfOneBroadcasterFails() = runBlocking {
		fun offer(source: FakeCatalogSource): SeriesOffer {
			source.addSeason("Staffel 1", listOf("1", "2"), listOf("3"))
			val pages = source.episodePages.getValue("Staffel 1").take(1)
			val series = source.item("series").copy(kind = CatalogItemKind.Series)
			return SeriesOffer(series, listOf(LoadedSeason(source.seasons.single(), pages)))
		}
		val offers = listOf(offer(ard), offer(arte))
		val season = uniteSeries(offers).single()
		assertEquals(2, season.openParts.size)
		arte.failsForEpisodes = true

		val changed = united.loadMoreEpisodes(offers, season)
		assertEquals(listOf(2, 1), changed.map { it.seasons.single().pages.size })

		// only the failing one has more now
		val nextSeason = uniteSeries(changed).single()
		assertThrows(IOException::class.java) { runBlocking { united.loadMoreEpisodes(changed, nextSeason) } }
		Unit
	}

	@Test
	fun theNextBroadcasterPlaysIfOneIsBlocked() = runBlocking {
		val offers = listOf(ard.item("a"), arte.item("b"))
		ard.videoError = GeoBlockedException()

		assertEquals(arte.videoUrl, united.loadBest(offers).videoUrl)

		arte.videoError = IOException()
		assertThrows(GeoBlockedException::class.java) {
			runBlocking { united.loadBest(offers) }
		}
		Unit
	}

	@Test
	fun theChosenBroadcasterPlays() = runBlocking {
		val offers = listOf(ard.item("a"), arte.item("b"))
		united.remember(offers, "Title")
		arte.videoUrl = "https://example.com/arte.mp4"

		assertEquals(ard.videoUrl, united.loadBest(offers).videoUrl)

		united.choose("title ", Arte)
		assertEquals(arte.videoUrl, united.loadBest(offers).videoUrl)
	}

	@Test
	fun theDownloadTakesTheVersionThatAllowsIt() = runBlocking {
		val offers = listOf(ard.item("a"), arte.item("b"))
		united.remember(offers, "Title")
		ard.videoUrl = "https://example.com/only-to-watch.csmil"
		assertEquals("ard:a", united.loadBest(offers).apiId)
		assertEquals(if (BuildConfig.DOWNLOADS_ENABLED) "arte:b" else "ard:a", united.loadForDownload(offers.first()).apiId)

		// nobody allows it, so the first one says why
		arte.videoUrl = ard.videoUrl
		assertEquals("ard:a", united.loadForDownload(offers.first()).apiId)
	}

	@Test
	fun theNextEpisodeCanComeFromAnotherBroadcaster() {
		val seasons = uniteSeries(listOf(offer(ard, "one", "two"), offer(arte, "one", "two", "three")))

		assertEquals("ard:two", episodeAfter(seasons, "arte:one", null)?.shown?.item?.libraryId)
		assertEquals("arte:three", episodeAfter(seasons, "ard:two", null)?.shown?.item?.libraryId)
		assertEquals(null, episodeAfter(seasons, "arte:three", null))
	}

	private fun offer(source: FakeCatalogSource, vararg titles: String): SeriesOffer {
		val episodes = titles.mapIndexed { index, title ->
			Episode(film(source, title, title, 1000 + index * 200), index + 1, null)
		}
		val season = LoadedSeason(Season("Staffel 1", "1"), listOf(EpisodePage(episodes, null, isRunningShow = false)))

		return SeriesOffer(CatalogItem("s", source.broadcaster, CatalogItemKind.Series, "Serie"), listOf(season))
	}
}

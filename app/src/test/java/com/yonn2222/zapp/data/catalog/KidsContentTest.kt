package com.yonn2222.zapp.data.catalog

import android.app.Application
import com.google.gson.Gson
import com.yonn2222.zapp.data.catalog.united.UnitedCatalog
import com.yonn2222.zapp.data.library.StoredShow
import com.yonn2222.zapp.data.library.toCatalogItem
import com.yonn2222.zapp.data.live.ChannelRepository
import com.yonn2222.zapp.data.profiles.ActiveProfile
import com.yonn2222.zapp.data.search.CatalogSearch
import com.yonn2222.zapp.data.search.MediathekSearch
import com.yonn2222.zapp.data.search.OwnRowRepository
import com.yonn2222.zapp.data.search.SearchRequest
import com.yonn2222.zapp.data.search.api.IMediathekApiService
import com.yonn2222.zapp.data.search.api.request.QueryRequest
import com.yonn2222.zapp.data.settings.AppSettings
import com.yonn2222.zapp.data.settings.Setting
import java.io.File
import kotlin.coroutines.EmptyCoroutineContext
import kotlinx.coroutines.flow.last
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.last
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.mockito.kotlin.mock
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

/** Nothing for adults comes through any of the ways to content. */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class)
class KidsContentTest {

	private val context = RuntimeEnvironment.getApplication()
	private val zdf = FakeCatalogSource(Broadcaster.Zdf)
	private val askedPages = mutableListOf<CatalogPage>()
	private var filter = ChannelFilter(testChannelTable, isForKids = true)

	private val catalog = createCatalog()

	private fun createCatalog() = CatalogRepository(
		sources = listOf(object : CatalogSource by zdf {
			override suspend fun loadPage(page: CatalogPage) = zdf.loadPage(page).also { askedPages.add(page) }
		}),
		rowGroups = testRowGroups,
		homeRowsFile = HomeRowsFile(context.cacheDir),
		channelFilter = { filter },
		parsingContext = EmptyCoroutineContext
	)
	private val search = CatalogSearch(listOf(zdf), { filter }, EmptyCoroutineContext)

	private val forKids = item("for kids", isForKids = true)
	private val kika = item("kika", channel = "KiKA")
	private val crime = item("crime")
	private val tooOld = item("too old", channel = "KiKA", isForKids = true, minimumAge = 12)

	private fun item(id: String, channel: String? = "ZDF", isForKids: Boolean? = null, minimumAge: Int? = null) =
		zdf.item(id).copy(channel = channel, isForKids = isForKids, minimumAge = minimumAge)

	@Test
	fun onlyWhatIsSurelyForChildrenStays() {
		assertTrue(filter.shows(forKids))
		assertTrue(filter.shows(kika))
		assertTrue(filter.shows(forKids.copy(minimumAge = 6)))
		assertFalse(filter.shows(crime))
		assertFalse(filter.shows(crime.copy(channel = null)))
		assertFalse(filter.shows(crime.copy(isForKids = false)))
		assertFalse(filter.shows(tooOld))
	}

	@Test
	fun ratingsOfTheBroadcastersAreUnderstood() {
		val ratings = mapOf("FSK12" to 12, "FSK 6" to 6, "FSK0" to 0, "none" to null, "NONE" to null, null to null)
		assertEquals(ratings, ratings.mapValues { (rating) -> minimumAge(rating) })
	}

	@Test
	fun everyPageIsTheOneForChildren() = runTest {
		zdf.rows = listOf(
			CatalogRow("1", "Serien", listOf(forKids, crime, kika, tooOld)),
			// everything in a row for children counts, but not above the age
			CatalogRow("2", "Zauberhafte Märchen", listOf(crime, item("scary", minimumAge = 16)), nextPage = "0"),
			CatalogRow("3", "Krimis", listOf(crime))
		)
		zdf.rowPages = listOf(listOf(item("tale"), item("scary", minimumAge = 16)))

		val rows = catalog.loadPage(CatalogPage.Home).last()
		assertEquals(listOf(listOf("for kids", "kika"), listOf("crime")), rows.map { row -> row.items.map { it.id } })
		assertEquals(listOf("tale"), catalog.loadNextRowPage(rows[1]).items.map { it.id })
		catalog.loadPage(CatalogPage.Films).last()
		assertEquals(listOf(CatalogPage.Kids), askedPages)

		// what was loaded for the child is not the home of the next profile
		filter = everyChannel
		catalog.loadPage(CatalogPage.Home).last()
		assertEquals(listOf(CatalogPage.Kids, CatalogPage.Home), askedPages)
	}

	@Test
	fun thePageForChildrenIsThereAfterARestartWithoutAsking() = runTest {
		zdf.rows = listOf(CatalogRow("1", "Serien", listOf(forKids)))
		catalog.loadPage(CatalogPage.Home).last()

		val rows = createCatalog().loadPage(CatalogPage.Home).last()

		assertEquals(listOf("for kids"), rows.single().items.map { it.id })
		assertEquals(listOf(CatalogPage.Kids), askedPages)
	}

	@Test
	fun offersKnownFromAnotherProfileAreCheckedAgain() = runTest {
		zdf.searchPages = listOf(listOf(SearchResult(crime.copy(title = "Same", durationSeconds = 5400))))
		val united = UnitedCatalog(
			catalog, listOf(zdf), { filter }, ItemCache(File(context.cacheDir, "offers.json")), testListedVideos(catalog), Setting(emptyMap(), ::emptyMap) {}
		)
		val film = crime.copy(source = Broadcaster.Ard, title = "Same", durationSeconds = 5400)

		assertEquals(0, united.findOffers(film).size)
		filter = everyChannel
		assertEquals(1, united.findOffers(film).size)
		filter = ChannelFilter(testChannelTable, isForKids = true)
		assertEquals(0, united.findOffers(film).size)
	}

	@Test
	fun rowsLoadedByAdultsAreNoRecommendations() = runTest {
		filter = everyChannel
		zdf.rows = listOf(CatalogRow("1", "Krimis", listOf(crime, kika, item("second", channel = "KiKA"), item("third", channel = "KiKA"))))
		catalog.loadPage(CatalogPage.Home).last()

		filter = ChannelFilter(testChannelTable, isForKids = true)

		assertEquals(listOf("kika", "second", "third"), catalog.loadedRows().flatMap { it.items }.map { it.id })
	}

	@Test
	fun detailsAndVideosAboveTheAgeAreRefused() = runTest {
		zdf.addSeason("Staffel 1", listOf("a", "b"))
		zdf.episodePages = zdf.episodePages.mapValues { (_, pages) ->
			pages.map { page ->
				page.copy(episodes = page.episodes.map { if (it.item.id == "b") it.copy(item = it.item.copy(minimumAge = 16)) else it })
			}
		}
		val series = catalog.loadSeries(forKids)

		assertEquals(
			listOf("a"),
			catalog.loadEpisodes(series.item, series.seasons.single(), pageKey = null).episodes.map { it.item.id }
		)
		listOf<suspend () -> Unit>(
			{ catalog.loadSeries(tooOld) }, { catalog.loadVideo(tooOld) }, { catalog.loadVideoAhead(tooOld) }
		).forEach { load ->
			assertTrue(runCatching { load() }.exceptionOrNull() is CatalogUnavailableException)
		}
	}

	@Test
	fun ageThatOnlyThePageNamesCountsAndStaysWithAStartedShow() = runTest {
		zdf.videoAge = 12
		listOf<suspend () -> Unit>({ catalog.loadVideo(forKids) }, { catalog.loadVideoAhead(forKids) }).forEach { load ->
			assertTrue(runCatching { load() }.exceptionOrNull() is CatalogUnavailableException)
		}

		filter = everyChannel
		val started = catalog.loadVideo(forKids)
		// a list of the broadcaster that knows less does not remove it
		val stored = StoredShow(mediathekShow = started).updatedWith(started.copy(minimumAge = null))
		assertEquals(12, stored.mediathekShow.toCatalogItem()?.minimumAge)
	}

	@Test
	fun searchAndOwnRowsOnlyFindContentForChildren() = runTest {
		zdf.searchPages = listOf(listOf(forKids, crime, kika, tooOld).map { SearchResult(it) })
		val ownRows = OwnRowRepository(
			setting = AppSettings(context, ActiveProfile(context)).ownRows,
			catalogSearch = search,
			channelFilter = { filter },
			cacheFile = File(context.cacheDir, "rows.json"),
			currentMillis = { 0 }
		)
		ownRows.save("Krimis", SearchRequest("krimi"))
		val row = ownRows.rows.value.single()

		assertEquals(listOf("for kids", "kika"), search.load(SearchRequest("krimi")).last().results.map { it.item.id })
		assertEquals(listOf("for kids", "kika"), ownRows.loadItems(row).last().map { it.id })
	}

	@Test
	fun classicModeOnlyAsksForTheChannelForChildren() = runTest {
		val requests = mutableListOf<String>()
		val api = object : IMediathekApiService {
			override suspend fun listShows(queryRequest: QueryRequest) = throw IllegalStateException()
				.also { requests.add(Gson().toJson(queryRequest)) }
		}

		runCatching { MediathekSearch(api) { filter }.load(SearchRequest("")) }

		val channels = Regex("\"query\":\"([^\"]+)\"").findAll(requests.single()).map { it.groupValues[1] }.toList()
		assertEquals(listOf("KiKA"), channels)
	}

	@Test
	fun liveAndShortcutsOnlyOpenTheChannelForChildren() {
		val channels = ChannelRepository(context, CoroutineScope(Dispatchers.Unconfined), mock()) { filter }

		assertEquals(listOf("kika"), channels.getChannelList().list.map { it.id })
		assertNotNull(channels.findChannel("kika"))
		assertNull(channels.findChannel("das_erste"))

		filter = ChannelFilter(testChannelTable, channelsOff = setOf("zdf"))
		assertNotNull(channels.findChannel("zdf"))
	}
}

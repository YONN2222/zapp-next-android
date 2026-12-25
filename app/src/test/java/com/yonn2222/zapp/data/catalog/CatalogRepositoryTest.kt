package com.yonn2222.zapp.data.catalog

import android.app.Application
import com.yonn2222.zapp.data.settings.EntryOrder
import java.io.File
import java.io.IOException
import kotlin.coroutines.EmptyCoroutineContext
import kotlin.time.Duration.Companion.minutes
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.last
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class)
class CatalogRepositoryTest {

	@get:Rule
	val temporaryFolder = TemporaryFolder()

	private val ard = FakeCatalogSource(Broadcaster.Ard)
	private val zdf = FakeCatalogSource(Broadcaster.Zdf)
	private var currentMillis = 0L
	private var channelFilter = everyChannel

	private lateinit var repository: CatalogRepository

	@Before
	fun setUp() {
		repository = createRepository()
	}

	@Test
	fun rowsOfAllSourcesFollowTheOrderOfTheSources() = runTest {
		ard.rows = listOf(ard.row("1"), ard.row("2"), ard.row("3"))
		zdf.rows = listOf(zdf.row("1"))

		assertEquals(listOf("ard:1", "ard:2", "ard:3", "zdf:1"), loadIds(CatalogPage.Series))
	}

	@Test
	fun addressLoadedAheadIsUsedOnceAndNotForLong() = runTest {
		var requests = 0
		repository = createRepository(object : CatalogSource by ard {
			override suspend fun loadVideo(item: CatalogItem) = ard.loadVideo(item).also { requests++ }
		})
		val item = ard.item("a")

		repository.loadVideoAhead(item)
		repository.loadVideoAhead(item)
		repository.loadVideo(item)
		assertEquals(1, requests)

		repository.loadVideo(item)
		assertEquals(2, requests)

		repository.loadVideoAhead(item)
		currentMillis += 5.minutes.inWholeMilliseconds
		repository.loadVideo(item)
		assertEquals(4, requests)
	}

	@Test
	fun videoGetsTheGenreOfItsRowOrOfTheRowWithItsSeries() = runTest {
		val series = ard.item("series")
		ard.rows = listOf(
			CatalogRow("1", "Neu online", listOf(ard.item("film"))),
			CatalogRow("2", "Krimis", listOf(ard.item("film"))),
			CatalogRow("3", "Komödien", listOf(ard.item("film"), series))
		)
		loadIds(CatalogPage.Films)

		assertEquals("crime", repository.loadVideo(ard.item("film")).genre)
		assertEquals("comedy", repository.loadVideo(ard.item("a").copy(seriesId = series.libraryId)).genre)
		assertEquals(null, repository.loadVideo(ard.item("unknown")).genre)
	}

	@Test
	fun rowsFollowTheOrderOfTheUser() = runTest {
		ard.rows = listOf(ard.row("1"))
		zdf.rows = listOf(zdf.row("1"))
		channelFilter = ChannelFilter(testChannelTable, EntryOrder(keys = listOf("zdf", "ard")))

		assertEquals(listOf("zdf:1", "ard:1"), loadIds(CatalogPage.Series))
	}

	@Test
	fun switchedOffBroadcasterIsNotAskedAndItsSavedRowsStayAway() = runTest {
		ard.rows = listOf(ard.row("1"))
		zdf.rows = listOf(zdf.row("1").copy(nextPage = "1"))
		zdf.rowPages = listOf(emptyList(), listOf(zdf.item("b")))
		val zdfRow = repository.loadPage(CatalogPage.Home).last().last()

		channelFilter = ChannelFilter(testChannelTable, EntryOrder(hiddenKeys = setOf("zdf")))
		val pages = createRepository().loadPage(CatalogPage.Home).toList()

		assertEquals(setOf(listOf("ard:1")), pages.map { rows -> rows.map { it.id } }.toSet())
		assertEquals(1, zdf.pageRequests)
		assertEquals(RowPage(emptyList(), nextPage = null), repository.loadNextRowPage(zdfRow))
	}

	@Test
	fun switchedOffChannelIsGoneFromCachedRowsAndNextPages() = runTest {
		val neo = zdf.item("neo").copy(channel = "ZDFneo")
		zdf.rows = listOf(CatalogRow("1", "Row", listOf(neo, zdf.item("a")), nextPage = "1"))
		zdf.rowPages = listOf(emptyList(), listOf(neo, zdf.item("b")), listOf(neo))
		loadIds(CatalogPage.Series)

		channelFilter = ChannelFilter(testChannelTable, channelsOff = setOf("zdf_neo"))
		val row = repository.loadPage(CatalogPage.Series).last().single()
		val nextPage = repository.loadNextRowPage(row)
		// a page without visible items must not end the row or break the next request
		val lastPage = repository.loadNextRowPage(row.copy(items = emptyList(), nextPage = nextPage.nextPage))

		assertEquals(listOf("a"), row.items.map { it.id })
		assertEquals(listOf("b"), nextPage.items.map { it.id })
		assertEquals(RowPage(emptyList(), nextPage = null), lastPage)
		assertEquals(1, zdf.pageRequests)
	}

	@Test
	fun pageWithOnlySwitchedOffChannelsIsEmptyAndNoError() = runTest {
		zdf.rows = listOf(CatalogRow("1", "Row", listOf(zdf.item("neo").copy(channel = "ZDFneo"))))
		channelFilter = ChannelFilter(testChannelTable, channelsOff = setOf("zdf_neo"))

		assertEquals(emptyList<String>(), loadIds(CatalogPage.Films))
	}

	@Test
	fun rowsAppearWithTheFirstAnswer() = runTest {
		ard.neverAnswers = true
		zdf.rows = listOf(zdf.row("1"))

		assertEquals(listOf("zdf:1"), repository.loadPage(CatalogPage.Films).first().map { it.id })
		assertEquals(0, currentTime)
	}

	@Test
	fun knownRowsOnlyChangeOnce() = runTest {
		ard.rows = listOf(ard.row("old"))
		zdf.rows = listOf(zdf.row("old"))
		loadIds(CatalogPage.Series)

		currentMillis += 20.minutes.inWholeMilliseconds
		ard.rows = listOf(ard.row("new"))
		zdf.rows = listOf(zdf.row("new"))
		val pages = repository.loadPage(CatalogPage.Series).toList()

		assertEquals(
			listOf(listOf("ard:old", "zdf:old"), listOf("ard:new", "zdf:new")),
			pages.map { rows -> rows.map { it.id } }
		)
	}

	@Test
	fun emptyRowsAndRepeatedItemsAreRemoved() = runTest {
		val item = ard.item("a")
		ard.rows = listOf(CatalogRow("1", "Leer", emptyList()), CatalogRow("2", "Row", listOf(item, item)))

		val rows = repository.loadPage(CatalogPage.Series).last()

		assertEquals(listOf("ard:2"), rows.map { it.id })
		assertEquals(listOf(item), rows.first().items)
	}

	@Test
	fun failingSourceDoesNotBreakThePage() = runTest {
		ard.error = IllegalStateException("unexpected json")
		zdf.rows = listOf(zdf.row("1"))

		assertEquals(listOf("zdf:1"), loadIds(CatalogPage.Films))
	}

	@Test
	fun slowSourceDoesNotBlockThePage() = runTest {
		ard.neverAnswers = true
		zdf.rows = listOf(zdf.row("1"))

		assertEquals(listOf("zdf:1"), loadIds(CatalogPage.Films))
	}

	@Test
	fun pageFailsOnlyWhenEverySourceFails() {
		ard.error = IOException()
		zdf.error = IOException()

		assertThrows(CatalogUnavailableException::class.java) {
			runTest { loadIds(CatalogPage.Films) }
		}
	}

	@Test
	fun rowsAreCachedForFifteenMinutes() = runTest {
		ard.rows = listOf(ard.row("1"))
		loadIds(CatalogPage.Series)
		currentMillis += 14.minutes.inWholeMilliseconds
		loadIds(CatalogPage.Series)
		assertEquals(1, ard.pageRequests)

		currentMillis += 1.minutes.inWholeMilliseconds
		loadIds(CatalogPage.Series)
		assertEquals(2, ard.pageRequests)
	}

	@Test
	fun expiredRowsAreUsedWhenLoadingFails() = runTest {
		ard.rows = listOf(ard.row("old"))
		zdf.rows = listOf(zdf.row("old"))
		loadIds(CatalogPage.Series)

		currentMillis += 20.minutes.inWholeMilliseconds
		ard.error = IOException()
		zdf.rows = listOf(zdf.row("new"))

		assertEquals(listOf("ard:old", "zdf:new"), loadIds(CatalogPage.Series))
	}

	@Test
	fun emptyAnswerKeepsTheCachedRows() = runTest {
		ard.rows = listOf(ard.row("good"))
		loadIds(CatalogPage.Home)

		currentMillis += 30.minutes.inWholeMilliseconds
		ard.rows = listOf(CatalogRow("empty", "Leer", emptyList()))

		assertEquals(listOf("ard:good"), loadIds(CatalogPage.Home))
		assertEquals(listOf("ard:good"), createRepository().loadPage(CatalogPage.Home).last().map { it.id })
	}

	@Test
	fun pageWithoutAnyUsableRowIsAnError() {
		ard.rows = emptyList()
		zdf.rows = listOf(CatalogRow("empty", "Leer", emptyList()))

		assertThrows(CatalogUnavailableException::class.java) {
			runTest { loadIds(CatalogPage.Films) }
		}
	}

	@Test
	fun parallelHomeLoadsKeepTheFreshRows() = runTest {
		ard.rows = listOf(ard.row("old"))
		loadIds(CatalogPage.Home)
		ard.rows = listOf(ard.row("fresh"))
		currentMillis += 30.minutes.inWholeMilliseconds
		repository = createRepository()

		val loads = (1..10).map { async { loadIds(CatalogPage.Home) } }

		assertTrue(loads.awaitAll().all { it == listOf("ard:fresh") })
		assertEquals(listOf("ard:fresh"), loadIds(CatalogPage.Home))
		ard.error = IOException()
		assertEquals(listOf("ard:fresh"), createRepository().loadPage(CatalogPage.Home).last().map { it.id })
	}

	@Test
	fun answeredSourceStaysCachedWhenThePageLoadIsCancelled() = runTest {
		ard.rows = listOf(ard.row("1"))
		zdf.neverAnswers = true
		val load = launch { loadIds(CatalogPage.Series) }
		runCurrent()

		load.cancelAndJoin()
		zdf.neverAnswers = false
		loadIds(CatalogPage.Series)

		assertEquals(1, ard.pageRequests)
		assertEquals(2, zdf.pageRequests)
	}

	@Test
	fun homeStartsWithRowsOfTheLastAppStartAndAsksAgainAfterHalfAnHour() = runTest {
		ard.rows = listOf(ard.row("old"))
		zdf.rows = listOf(zdf.row("old"))
		loadIds(CatalogPage.Home)
		ard.rows = listOf(ard.row("new"))
		zdf.rows = listOf(zdf.row("new"))
		val old = listOf("ard:old", "zdf:old")
		val new = listOf("ard:new", "zdf:new")

		suspend fun startApp(isRefresh: Boolean = false) =
			createRepository().loadPage(CatalogPage.Home, isRefresh).toList().map { rows -> rows.map { it.id } }

		currentMillis += 29.minutes.inWholeMilliseconds
		assertEquals(listOf(old), startApp())
		assertEquals(1 to 1, ard.pageRequests to zdf.pageRequests)

		currentMillis += 1.minutes.inWholeMilliseconds
		assertEquals(listOf(old, new), startApp())
		assertEquals(listOf(new), startApp())
		assertEquals(2 to 2, ard.pageRequests to zdf.pageRequests)

		// the user pulls the page down, or the clock was wrong when the rows were stored
		startApp(isRefresh = true)
		currentMillis -= 60.minutes.inWholeMilliseconds
		startApp()
		assertEquals(4 to 4, ard.pageRequests to zdf.pageRequests)
	}

	@Test
	fun homeWorksOfflineWithRowsOfTheLastAppStart() = runTest {
		ard.rows = listOf(ard.row("old"))
		loadIds(CatalogPage.Home)

		ard.error = IOException()
		zdf.error = IOException()
		val rows = createRepository().loadPage(CatalogPage.Home).last()

		assertEquals(listOf(ard.row("old").items), rows.map { it.items })
	}

	@Test
	fun unreadableHomeFileIsIgnored() = runTest {
		ard.rows = listOf(ard.row("1"))
		loadIds(CatalogPage.Home)
		temporaryFolder.root.listFiles()!!.forEach { file: File -> file.writeText("[{") }

		val pages = createRepository().loadPage(CatalogPage.Home).toList()

		assertEquals(listOf("ard:1"), pages.single().map { it.id })
	}

	@Test
	fun seasonsAreAscending() = runTest {
		ard.seasons = listOf(Season("Extras", "c"), Season("Staffel 10", "a"), Season("Staffel 2", "b"))

		val series = repository.loadSeries(ard.item("a"))

		assertEquals(listOf("Staffel 2", "Staffel 10", "Extras"), series.seasons.map { it.title })
	}

	@Test
	fun episodesKnowTheirSeriesAndSeasonAndAppearOnce() = runTest {
		ard.addSeason("Staffel 1", listOf("a", "a", "b"))

		val page = repository.loadEpisodes(ard.item("series"), ard.seasons.single(), pageKey = null)

		assertEquals(listOf("a", "b"), page.episodes.map { it.item.id })
		assertEquals("ard:series", page.episodes.first().item.seriesId)
		assertEquals("Staffel 1", repository.loadVideo(page.episodes.first().item).seasonTitle)
	}

	@Test
	fun expiredEpisodesAreUsedWhenLoadingFails() = runTest {
		ard.addSeason("Staffel 1", listOf("a"))
		val season = ard.seasons.single()
		repository.loadEpisodes(ard.item("series"), season, pageKey = null)

		currentMillis += 20.minutes.inWholeMilliseconds
		ard.error = IOException()

		assertEquals(1, repository.loadEpisodes(ard.item("series"), season, pageKey = null).episodes.size)
	}

	@Test
	fun parsingRunsOnAnotherThread() = runTest {
		val threads = mutableSetOf<Thread>()
		val source = object : CatalogSource by ard {
			override suspend fun loadPage(page: CatalogPage) = ard.rows.also { threads += Thread.currentThread() }
			override suspend fun loadSeries(item: CatalogItem) =
				SeriesDetails(item, emptyList()).also { threads += Thread.currentThread() }
			override suspend fun loadVideo(item: CatalogItem) =
				ard.loadVideo(item).also { threads += Thread.currentThread() }
		}
		ard.rows = listOf(ard.row("1"))
		val repository =
			CatalogRepository(listOf(source), testRowGroups, HomeRowsFile(temporaryFolder.root), { everyChannel })

		repository.loadPage(CatalogPage.Films).last()
		repository.loadSeries(ard.item("a"))
		repository.loadVideo(ard.item("a"))

		assertTrue(threads.isNotEmpty() && Thread.currentThread() !in threads)
	}

	@Test
	fun videoGetsLibraryIdAndImage() = runTest {
		val item = zdf.item("a").copy(landscapeImageUrl = "https://example.com/image.jpg")

		val show = repository.loadVideo(item)

		assertEquals("zdf:a", show.apiId)
		assertEquals("https://example.com/image.jpg", show.imageUrl)
	}

	private fun createRepository(vararg sources: CatalogSource = arrayOf(zdf, ard)) = CatalogRepository(
		sources = sources.toList(),
		rowGroups = testRowGroups,
		homeRowsFile = HomeRowsFile(temporaryFolder.root),
		channelFilter = { channelFilter },
		currentMillis = { currentMillis },
		// the time of tests only passes by itself on their own thread
		parsingContext = EmptyCoroutineContext
	)

	private suspend fun loadIds(page: CatalogPage) = repository.loadPage(page).last().map { it.id }
}

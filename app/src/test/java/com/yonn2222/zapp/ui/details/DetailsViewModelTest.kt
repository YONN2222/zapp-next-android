package com.yonn2222.zapp.ui.details

import android.app.Application
import androidx.lifecycle.viewModelScope
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.google.gson.JsonSyntaxException
import com.yonn2222.zapp.BuildConfig
import com.yonn2222.zapp.data.catalog.Broadcaster
import com.yonn2222.zapp.data.catalog.CatalogItem
import com.yonn2222.zapp.data.catalog.CatalogItemKind
import com.yonn2222.zapp.data.catalog.CatalogRepository
import com.yonn2222.zapp.data.catalog.FakeCatalogSource
import com.yonn2222.zapp.data.catalog.HomeRowsFile
import com.yonn2222.zapp.data.catalog.SearchResult
import com.yonn2222.zapp.data.catalog.everyChannel
import com.yonn2222.zapp.data.catalog.testRowGroups
import com.yonn2222.zapp.data.catalog.testSimilarShows
import com.yonn2222.zapp.data.catalog.testUnitedCatalog
import com.yonn2222.zapp.data.library.MediathekRepository
import com.yonn2222.zapp.data.library.SavedItemRepository
import com.yonn2222.zapp.data.library.ZappDatabase
import com.yonn2222.zapp.data.profiles.ActiveProfile
import java.io.IOException
import kotlin.time.Duration.Companion.minutes
import com.yonn2222.zapp.ui.download.DownloadOffer
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.job
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class)
class DetailsViewModelTest {

	@get:Rule
	val temporaryFolder = TemporaryFolder()

	private val source = FakeCatalogSource(Broadcaster.Ard)
	private val series = source.item("series").copy(kind = CatalogItemKind.Series)
	private val activeProfile = ActiveProfile(ApplicationProvider.getApplicationContext())
	private var currentMillis = 0L
	private lateinit var database: ZappDatabase
	private lateinit var viewModel: DetailsViewModel
	private val viewModels = mutableListOf<DetailsViewModel>()

	@Before
	fun setUp() {
		Dispatchers.setMain(UnconfinedTestDispatcher())
		database = Room.inMemoryDatabaseBuilder(
			ApplicationProvider.getApplicationContext(),
			ZappDatabase::class.java
		).build()
		source.addSeason("Staffel 1", listOf("a", "b"), listOf("c"))

		viewModel = createViewModel(series)
	}

	private fun createViewModel(item: CatalogItem, sources: List<FakeCatalogSource> = listOf(source)): DetailsViewModel {
		val catalog = CatalogRepository(
			sources, testRowGroups, HomeRowsFile(temporaryFolder.root), { everyChannel }, { currentMillis }
		)

		return DetailsViewModel(
			item,
			catalog,
			MediathekRepository(database, activeProfile),
			SavedItemRepository(database, activeProfile),
			testUnitedCatalog(catalog, sources, temporaryFolder.root),
			testSimilarShows(catalog, sources, temporaryFolder.root)
		).also { viewModels += it }
	}

	@After
	fun tearDown() {
		// what still loads must not come back to a main thread that is gone
		runBlocking { viewModels.forEach { it.viewModelScope.coroutineContext.job.cancelAndJoin() } }
		database.close()
		Dispatchers.resetMain()
	}

	@Test
	fun brokenAnswerForTheAddressAheadIsNoCrash() = runBlocking {
		source.videoError = JsonSyntaxException("<html>")

		viewModel = createViewModel(series)

		assertEquals(null, viewModel.state.first { it.nextEpisode != null }.error)
	}

	@Test
	fun aForbiddenDownloadIsOnlySaidWhenItIsCertain() = runBlocking {
		source.videoUrl = "https://example.com/only-to-watch.csmil"
		val film = source.item("film")

		val answer = CompletableDeferred<Unit>()
		source.beforeVideo = { answer.await() }

		viewModel = createViewModel(film)
		assertEquals(DownloadOffer.Loading, viewModel.state.first { it.isLoading }.downloadOffer)
		answer.complete(Unit)
		assertEquals(DownloadOffer.Refused, viewModel.state.first { !it.isLoading }.downloadOffer)

		source.videoError = IOException()
		viewModel = createViewModel(source.item("no answer"))
		assertEquals(DownloadOffer.None, viewModel.state.first { it.error != null }.downloadOffer)
	}

	@Test
	fun oneBroadcasterThatAllowsTheDownloadIsEnough() = runBlocking {
		assumeTrue(BuildConfig.DOWNLOADS_ENABLED)
		val film = source.item("film").copy(title = "Der Fund", durationSeconds = 5400)
		val arte = FakeCatalogSource(Broadcaster.Arte)
		arte.searchPages = listOf(listOf(SearchResult(film.copy(id = "other", source = Broadcaster.Arte))))
		source.videoUrl = "https://example.com/only-to-watch.csmil"
		val offers = mutableListOf<DownloadOffer>()
		val answer = CompletableDeferred<Unit>()
		arte.beforeVideo = { answer.await() }

		viewModel = createViewModel(film, listOf(source, arte))
		val collecting = launch(Dispatchers.Unconfined) { viewModel.state.collect { offers += it.downloadOffer } }
		viewModel.state.first { it.offers.size == 2 }
		answer.complete(Unit)
		viewModel.state.first { it.downloadOffer != DownloadOffer.Loading }
		collecting.cancelAndJoin()

		assertEquals(listOf(DownloadOffer.Loading, DownloadOffer.Allowed), offers.distinct())
	}

	@Test
	fun theDownloadOfAnEpisodeStaysPossibleIfNobodyKnows() = runBlocking {
		source.videoError = IOException()
		viewModel = createViewModel(series)
		assertEquals(DownloadOffer.Allowed, viewModel.state.first { it.nextEpisode != null && it.downloadOffer != DownloadOffer.Loading }.downloadOffer)

		source.seasons = emptyList()
		viewModel = createViewModel(source.item("empty").copy(kind = CatalogItemKind.Series))
		assertEquals(DownloadOffer.None, viewModel.state.first { it.downloadOffer != DownloadOffer.Loading }.downloadOffer)
	}

	@Test
	fun loadedEpisodesStayWhenTheNextPageIsLoadedMuchLater() = runBlocking {
		assertEquals(listOf("a", "b"), episodesWhen { true })

		currentMillis += 20.minutes.inWholeMilliseconds
		viewModel.loadMoreEpisodes()

		assertEquals(listOf("a", "b", "c"), episodesWhen { !it.hasMore })
	}

	@Test
	fun loadedEpisodesStayWhenTheNextPageFails() = runBlocking {
		episodesWhen { true }

		source.error = IOException()
		viewModel.loadMoreEpisodes()
		assertEquals(listOf("a", "b"), episodesWhen { it.haveEpisodesFailed })

		source.error = null
		viewModel.loadMoreEpisodes()
		assertEquals(listOf("a", "b", "c"), episodesWhen { !it.hasMore })
	}

	@Test
	fun seasonsAndRetryStayWhenTheFirstPageFails() = runBlocking {
		viewModel.state.first { it.season?.episodes?.isNotEmpty() == true }
		source.failsForEpisodes = true
		val otherSeries = createViewModel(source.item("other").copy(kind = CatalogItemKind.Series))

		val failed = otherSeries.state.first { it.haveEpisodesFailed }
		assertEquals(listOf("Staffel 1"), failed.seasons.map { it.title })
		assertEquals(null, failed.nextEpisode)

		source.failsForEpisodes = false
		otherSeries.loadMoreEpisodes()

		val loaded = otherSeries.state.first { it.nextEpisode != null && it.season?.episodes?.size == 2 }
		assertEquals("a", loaded.nextEpisode?.shown?.item?.id)
	}

	@Test
	fun failureOfAnotherSeasonIsShownAndKeepsTheNextEpisode() = runBlocking {
		source.addSeason("Staffel 2", listOf("d", "e"))
		val found = createViewModel(series)
		found.state.first { it.nextEpisode != null && it.season?.episodes?.isNotEmpty() == true }

		source.failsForEpisodes = true
		// the first season is cached, the second one is not
		finishFirstEpisodeOfTheSecondSeason()

		val failed = found.state.first { it.error != null }
		assertEquals("a", failed.nextEpisode?.shown?.item?.id)
		assertEquals(listOf("Staffel 1", "Staffel 2"), failed.seasons.map { it.title })
		assertEquals(false, failed.haveEpisodesFailed)

		source.failsForEpisodes = false
		found.load()

		assertEquals("e", found.state.first { it.error == null && !it.isLoading }.nextEpisode?.shown?.item?.id)
	}

	private suspend fun finishFirstEpisodeOfTheSecondSeason() {
		val library = MediathekRepository(database, activeProfile)
		val show = source.loadVideo(source.item("d")).copy(
			apiId = "ard:d",
			seriesId = series.libraryId,
			seasonTitle = "Staffel 2"
		)
		val id = library.persistOrUpdateShow(show).first().id
		library.setPlaybackPosition(id, positionMillis = 1000, durationMillis = 1000)
	}

	private val DetailsState.hasMore: Boolean
		get() = season?.openParts?.isNotEmpty() != false

	/** Waits until the episodes of the season are there. */
	private suspend fun episodesWhen(condition: (DetailsState) -> Boolean): List<String> {
		val state = viewModel.state.first {
			it.season?.episodes?.isNotEmpty() == true && !it.isLoading && !it.isLoadingEpisodes && condition(it)
		}
		return state.season!!.episodes.map { it.shown.item.id }
	}
}

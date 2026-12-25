package com.yonn2222.zapp.data.catalog

import android.app.Application
import com.yonn2222.zapp.data.library.MediathekShow
import com.yonn2222.zapp.data.library.PersistedMediathekShow
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class)
class NextEpisodeTest {

	@get:Rule
	val temporaryFolder = TemporaryFolder()

	private val source = FakeCatalogSource(Broadcaster.Ard)

	@Test
	fun newSeriesStartsWithTheFirstEpisode() = runTest {
		addTwoSeasons()

		assertEquals("Staffel 1: 1-1", nextEpisode())
		assertEquals(listOf("Staffel 1" to null), source.episodeRequests)
	}

	@Test
	fun runningShowStartsWithTheNewestEpisode() = runTest {
		source.addSeason("2025", listOf("2025-b", "2025-a"), isNumbered = false)
		source.addSeason("2026", listOf("2026-c", "2026-b", "2026-a"), isNumbered = false)

		assertEquals("2026: 2026-c", nextEpisode())
		assertEquals("2026: 2026-c", nextEpisode(watched("2026-a", "2026", progress = 1f)))
		assertEquals("2025: 2025-a", nextEpisode(watched("2025-a", "2025", progress = 0.5f)))
	}

	@Test
	fun startedEpisodeIsFoundWithoutLoadingEpisodes() = runTest {
		addTwoSeasons()

		assertEquals("Staffel 1: 1-3", nextEpisode(watched("1-3", "Staffel 1", progress = 0.5f)))
		assertEquals(0, source.episodeRequests.size)
	}

	@Test
	fun unnumberedSeasonsStartWithTheLatestOne() = runTest {
		source.addSeason("Staffel 1", listOf("old"), isNumbered = false)
		source.addSeason("Staffel 2", listOf("new"), isNumbered = false)
		source.addSeason("Extras", listOf("extra"), isNumbered = false)

		assertEquals("Staffel 2: new", nextEpisode())
	}

	@Test
	fun pilotWithoutNumberIsFollowedByNumberedSeasons() = runTest {
		source.addSeason("Staffel 1", listOf("pilot"), isNumbered = false)
		source.addSeason("Staffel 2", listOf("2-1"))
		source.addSeason("Staffel 3", listOf("3-1"))

		assertEquals("Staffel 1: pilot", nextEpisode())
	}

	@Test
	fun episodeOnTwoPagesDoesNotFollowItself() = runTest {
		source.addSeason("Staffel 1", listOf("a", "b"), listOf("b", "c"))

		assertEquals("Staffel 1: c", nextEpisode(watched("b", "Staffel 1", progress = 1f)))
	}

	@Test
	fun finishedEpisodeLeadsToTheNextOneAcrossPagesAndSeasons() = runTest {
		addTwoSeasons()

		assertEquals("Staffel 1: 1-2", nextEpisode(watched("1-1", "Staffel 1", progress = 0.96f)))
		assertEquals("Staffel 1: 1-3", nextEpisode(watched("1-2", "Staffel 1", progress = 1f)))
		assertEquals("Staffel 2: 2-1", nextEpisode(watched("1-3", "Staffel 1", progress = 1f)))
		assertEquals("Staffel 2: 2-1", nextEpisode(watched("2-1", "Staffel 2", progress = 1f)))
	}

	@Test
	fun unknownEpisodeLeadsToTheStart() = runTest {
		addTwoSeasons()

		assertEquals("Staffel 1: 1-1", nextEpisode(watched("gone", "Staffel 2", progress = 1f)))
		assertEquals("Staffel 1: 1-1", nextEpisode(watched("2-1", "Staffel 9", progress = 1f)))
	}

	@Test
	fun pagesAndSeasonsWithoutEpisodesAreSkipped() = runTest {
		source.addSeason("Staffel 1", emptyList())
		source.addSeason("Staffel 2", emptyList(), listOf("a"))

		assertEquals("Staffel 2: a", nextEpisode())
	}

	@Test
	fun seriesWithoutEpisodesHasNone() = runTest {
		assertNull(nextEpisode())

		source.addSeason("Staffel 1", emptyList())
		assertNull(nextEpisode())
	}

	@Test
	fun endedEpisodeIsFollowedByTheNextOneAcrossPagesAndSeasons() = runTest {
		addTwoSeasons()

		assertEquals("1-2", episodeAfter("1-1", "Staffel 1"))
		assertEquals("1-3", episodeAfter("1-2", "Staffel 1"))
		assertEquals("2-1", episodeAfter("1-3", "Staffel 1"))
		assertNull(episodeAfter("2-1", "Staffel 2"))
	}

	@Test
	fun blockedEpisodesAreSkipped() = runTest {
		source.blocked = setOf("1-1", "1-3", "2-1")
		source.addSeason("Staffel 1", listOf("1-1", "1-2"), listOf("1-3", "1-4"))
		source.addSeason("Staffel 2", listOf("2-1", "2-2"))

		assertEquals("Staffel 1: 1-2", nextEpisode())
		assertEquals("Staffel 1: 1-4", nextEpisode(watched("1-2", "Staffel 1", progress = 1f)))
		assertEquals("Staffel 2: 2-2", nextEpisode(watched("1-4", "Staffel 1", progress = 1f)))
		assertEquals("1-4", episodeAfter("1-2", "Staffel 1"))
	}

	@Test
	fun aSeriesThatIsBlockedCompletelyShowsItsFirstEpisode() = runTest {
		source.blocked = setOf("a", "b")
		source.addSeason("Staffel 1", listOf("a", "b"))

		assertEquals("Staffel 1: a", nextEpisode())
	}

	@Test
	fun aBlockedNewestEpisodeOfARunningShowIsSkipped() = runTest {
		source.blocked = setOf("c", "b")
		source.addSeason("2026", listOf("d", "c", "b", "a"), isNumbered = false)

		assertEquals("d", episodeAfter("a", "2026"))
	}

	@Test
	fun theCountryDecidesAboutEpisodesWithALimit() = runTest {
		val limit = CountryLimit(allowed = setOf("DE"))
		source.addSeason("Staffel 1", listOf("a", "b"))
		source.episodePages = source.episodePages.mapValues { (_, pages) ->
			pages.map { page -> page.copy(episodes = page.episodes.map { if (it.item.id == "a") it.copy(countryLimit = limit) else it }) }
		}

		assertEquals("a", firstEpisodeIn("DE"))
		assertEquals("b", firstEpisodeIn("AT"))
		assertEquals("a", firstEpisodeIn(null))
		assertTrue(CountryLimit(excluded = setOf("CH")).blocks("CH"))
		assertFalse(CountryLimit(excluded = setOf("CH")).blocks("DE"))
	}

	private suspend fun firstEpisodeIn(country: String?): String? {
		val repository = CatalogRepository(
			listOf(source), testRowGroups, HomeRowsFile(temporaryFolder.root), { everyChannel }, currentCountry = { country }
		)
		return repository.findNextEpisode(repository.loadSeries(source.item("series")), null)?.episode?.item?.id
	}

	@Test
	fun endedEpisodeOfARunningShowIsFollowedByTheNewerOne() = runTest {
		source.addSeason("2026", listOf("2026-c", "2026-b", "2026-a"), isNumbered = false)

		assertEquals("2026-b", episodeAfter("2026-a", "2026"))
		assertNull(episodeAfter("2026-c", "2026"))
	}

	@Test
	fun filmsAndUnknownEpisodesAreFollowedByNothing() = runTest {
		addTwoSeasons()

		assertNull(episodeAfter("gone", "Staffel 1"))
		assertNull(episodeAfter("1-1", "Staffel 1", seriesId = null))
	}

	private suspend fun episodeAfter(id: String, seasonTitle: String, seriesId: String? = "ard:series"): String? {
		val repository = CatalogRepository(listOf(source), testRowGroups, HomeRowsFile(temporaryFolder.root), { everyChannel })
		val show = watched(id, seasonTitle, progress = 1f).mediathekShow.copy(seriesId = seriesId)

		return repository.findEpisodeAfter(show)?.id
	}

	private fun addTwoSeasons() {
		source.addSeason("Staffel 1", listOf("1-1", "1-2"), listOf("1-3"))
		source.addSeason("Staffel 2", listOf("2-1"))
	}

	private suspend fun nextEpisode(lastWatched: PersistedMediathekShow? = null): String? {
		val repository = CatalogRepository(listOf(source), testRowGroups, HomeRowsFile(temporaryFolder.root), { everyChannel })
		val next = repository.findNextEpisode(repository.loadSeries(source.item("series")), lastWatched)

		return next?.let { "${it.seasonTitle}: ${it.episode.item.id}" }
	}

	private fun watched(id: String, seasonTitle: String, progress: Float) = PersistedMediathekShow(
		playbackPosition = (progress * 1000).toLong(),
		videoDuration = 1000,
		mediathekShow = MediathekShow(
			apiId = "ard:$id",
			title = id,
			channel = "ARD",
			videoUrl = "https://a.de",
			seasonTitle = seasonTitle
		)
	)
}

package com.yonn2222.zapp.data.follow

import android.app.Application
import com.yonn2222.zapp.data.catalog.Broadcaster
import com.yonn2222.zapp.data.catalog.CatalogItem
import com.yonn2222.zapp.data.catalog.CatalogItemKind
import com.yonn2222.zapp.data.catalog.CatalogRepository
import com.yonn2222.zapp.data.catalog.FakeCatalogSource
import com.yonn2222.zapp.data.catalog.HomeRowsFile
import com.yonn2222.zapp.data.catalog.everyChannel
import com.yonn2222.zapp.data.catalog.testRowGroups
import com.yonn2222.zapp.data.catalog.withoutArd
import com.yonn2222.zapp.data.settings.Setting
import java.io.IOException
import kotlinx.coroutines.test.runTest
import org.joda.time.LocalTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class)
class FollowRepositoryTest {

	@get:Rule
	val temporaryFolder = TemporaryFolder()

	private var stored = emptyList<FollowedSeries>()
	private val setting = Setting(emptyList(), { stored }) { stored = it }
	private var source = FakeCatalogSource(Broadcaster.Ard)
	private var channelFilter = everyChannel
	private val series = CatalogItem("series", Broadcaster.Ard, CatalogItemKind.Series, "Tatort")

	@Test
	fun existingEpisodesAreNotNew() = runTest {
		repository().toggle(series)
		source.addSeason("Staffel 1", listOf("a", "b"))

		assertEquals(emptyList<String>(), newEpisodes())
		assertEquals(emptyList<String>(), newEpisodes())
	}

	@Test
	fun everyEpisodeIsReportedOnce() = runTest {
		repository().toggle(series)
		source.addSeason("Staffel 1", listOf("a"), listOf("b"))
		newEpisodes()

		source = FakeCatalogSource(Broadcaster.Ard)
		source.addSeason("Staffel 1", listOf("a"), listOf("b", "c", "d"))
		assertEquals(listOf("d", "c"), newEpisodes())
		assertEquals(emptyList<String>(), newEpisodes())

		source.addSeason("Staffel 2", listOf("e"))
		assertEquals(listOf("e"), newEpisodes())
	}

	@Test
	fun aBroadcasterThatIsSwitchedOffIsNotAskedUntilItIsBack() = runTest {
		repository().toggle(series)
		source.addSeason("Staffel 1", listOf("a"))
		newEpisodes()

		source = FakeCatalogSource(Broadcaster.Ard)
		source.addSeason("Staffel 1", listOf("a", "b"))
		channelFilter = withoutArd
		assertEquals(emptyList<String>(), newEpisodes())

		channelFilter = everyChannel
		assertEquals(listOf("b"), newEpisodes())
	}

	@Test
	fun theWorkerAndTheAppDoNotOverwriteEachOther() = runTest {
		val app = repository()
		app.toggle(series)
		source.addSeason("Staffel 1", listOf("a"))
		val worker = repository(Setting(emptyList(), { stored }) { stored = it })
		val followed = worker.series.value.single()

		app.toggle(series.copy(id = "later"))
		worker.findNewEpisodes(followed)
		assertEquals(listOf("series", "later"), stored.map { it.item.id })

		app.toggle(series.copy(id = "later"))
		assertEquals(listOf("ard:a"), stored.single().knownEpisodeIds)
	}

	@Test
	fun olderEpisodesOfARunningShowAreNotNew() = runTest {
		repository().toggle(series)
		source.addSeason("2026", listOf("c", "b"), isNumbered = false)
		newEpisodes()

		// "c" is gone and "a" has moved up into the first page
		source = FakeCatalogSource(Broadcaster.Ard)
		source.addSeason("2026", listOf("d", "b", "a"), isNumbered = false)

		assertEquals(listOf("d"), newEpisodes())
	}

	@Test
	fun failedLookupForgetsNothing() = runTest {
		repository().toggle(series)
		source.addSeason("Staffel 1", listOf("a"))
		newEpisodes()

		source.error = IOException()
		assertTrue(runCatching { newEpisodes() }.exceptionOrNull() is IOException)

		source = FakeCatalogSource(Broadcaster.Ard)
		source.addSeason("Staffel 1", listOf("a", "b"))
		assertEquals(listOf("b"), newEpisodes())
	}

	@Test
	fun nightLastsFromTenToEight() {
		val hours = (0..23).filter { isNight(LocalTime(it, 30)) }

		assertEquals(listOf(0, 1, 2, 3, 4, 5, 6, 7, 22, 23), hours)
	}

	private suspend fun newEpisodes(): List<String> {
		val followed = setting.value.value.single()
		return repository().findNewEpisodes(followed).map { it.item.id }
	}

	/** A new one every time, because the catalog keeps the episodes for some minutes. */
	private fun repository(setting: Setting<List<FollowedSeries>> = this.setting) = FollowRepository(
		setting,
		CatalogRepository(listOf(source), testRowGroups, HomeRowsFile(temporaryFolder.root), { channelFilter }, currentMillis = { 0 })
	)
}

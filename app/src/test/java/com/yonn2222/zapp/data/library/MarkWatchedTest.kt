package com.yonn2222.zapp.data.library

import android.app.Application
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.yonn2222.zapp.data.catalog.Broadcaster
import com.yonn2222.zapp.data.catalog.CatalogItem
import com.yonn2222.zapp.data.catalog.CatalogItemKind
import com.yonn2222.zapp.data.profiles.ActiveProfile
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class)
class MarkWatchedTest {

	private val context = ApplicationProvider.getApplicationContext<Application>()
	private val database = Room.inMemoryDatabaseBuilder(context, ZappDatabase::class.java).build()
	private val library = MediathekRepository(database, ActiveProfile(context))

	private fun episode(id: String) = CatalogItem(
		id, Broadcaster.Ard, CatalogItemKind.Video, id, durationSeconds = 100, seriesId = "ard:series"
	)

	@After
	fun tearDown() = database.close()

	@Test
	fun wholeSeasonIsFinishedAndTheLastOneWasWatchedLast() = runBlocking {
		library.markWatched(listOf(episode("a"), episode("b")), "Series")

		val shows = library.getStartedShows().first()
		assertEquals(listOf("ard:b", "ard:a"), shows.map { it.mediathekShow.apiId })
		assertEquals(listOf(true, true), shows.map { it.isFinished })
		assertEquals("ard:b", library.getLastWatchedEpisode("ard:series").first()?.mediathekShow?.apiId)
	}

	@Test
	fun markingKeepsTheAddressesAndUnmarkingForgetsThePosition() = runBlocking {
		val loaded = episode("a").toShow("Series").copy(videoUrl = "https://example.com/a.mp4")
		library.persistOrUpdateShow(loaded).first()

		library.markWatched(listOf(episode("a")), "Series")
		assertEquals("https://example.com/a.mp4", library.getStartedShows().first().single().mediathekShow.videoUrl)

		library.resetPlaybackPosition("ard:a")
		assertEquals(emptyList<PersistedMediathekShow>(), library.getStartedShows().first())
	}
}

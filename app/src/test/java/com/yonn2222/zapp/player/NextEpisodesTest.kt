package com.yonn2222.zapp.player

import android.app.Application
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.yonn2222.zapp.data.catalog.Broadcaster
import com.yonn2222.zapp.data.catalog.CatalogItemKind
import com.yonn2222.zapp.data.catalog.CatalogRepository
import com.yonn2222.zapp.data.catalog.FakeCatalogSource
import com.yonn2222.zapp.data.catalog.HomeRowsFile
import com.yonn2222.zapp.data.catalog.PlayableVideo
import com.yonn2222.zapp.data.catalog.VideoPreparer
import com.yonn2222.zapp.data.catalog.everyChannel
import com.yonn2222.zapp.data.catalog.testRowGroups
import com.yonn2222.zapp.data.catalog.testUnitedCatalog
import com.yonn2222.zapp.data.library.MediathekRepository
import com.yonn2222.zapp.data.library.ZappDatabase
import com.yonn2222.zapp.data.profiles.ActiveProfile
import com.yonn2222.zapp.data.settings.AppSettings
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.withTimeoutOrNull
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class)
class NextEpisodesTest {

	@get:Rule
	val temporaryFolder = TemporaryFolder()

	private val context = ApplicationProvider.getApplicationContext<Application>()
	private val database = Room.inMemoryDatabaseBuilder(context, ZappDatabase::class.java).build()
	private val library = MediathekRepository(database, ActiveProfile(context))
	private val source = FakeCatalogSource(Broadcaster.Ard).apply { addSeason("Staffel 1", listOf("one", "two")) }
	private val catalog by lazy {
		CatalogRepository(listOf(source), testRowGroups, HomeRowsFile(temporaryFolder.root), { everyChannel })
	}
	private val united by lazy { testUnitedCatalog(catalog, listOf(source), temporaryFolder.root) }
	private val preparer by lazy { VideoPreparer(catalog, library, united) }
	private val scope = CoroutineScope(Dispatchers.Default)
	private val played = CompletableDeferred<VideoInfo>()
	private val nextEpisodes by lazy {
		NextEpisodes(
			context, united, library, preparer, AppSettings(context, ActiveProfile(context)), scope,
			play = { played.complete(it) }
		)
	}

	@After
	fun tearDown() {
		scope.cancel()
		database.close()
	}

	@Test
	fun countsDownInTheLastSecondsAndStartsAtTheEnd() = runBlocking {
		playFirstEpisode()

		nextEpisodes.onPositionChanged(remainingMillis = 21_000)
		assertNull(nextEpisodes.next.value!!.secondsLeft)

		nextEpisodes.onPositionChanged(remainingMillis = 11_500)
		assertEquals(12, nextEpisodes.next.value!!.secondsLeft)

		// the user has gone back
		nextEpisodes.onPositionChanged(remainingMillis = 40_000)
		assertNull(nextEpisodes.next.value!!.secondsLeft)

		nextEpisodes.onVideoEnded()
		assertEquals("Title two", withTimeout(60.seconds) { played.await() }.title)
	}

	@Test
	fun nothingStartsByItselfAfterTheUserHasChosenTheCredits() = runBlocking {
		playFirstEpisode()

		nextEpisodes.cancel()
		nextEpisodes.onPositionChanged(remainingMillis = 5_000)
		nextEpisodes.onVideoEnded()

		assertNull(nextEpisodes.next.value!!.secondsLeft)
		assertNull(withTimeoutOrNull(1.seconds) { played.await() })
	}

	private suspend fun playFirstEpisode() {
		val series = source.item("series").copy(kind = CatalogItemKind.Series)
		val id = (preparer.prepare(series) as PlayableVideo.Saved).showId

		nextEpisodes.search(VideoInfo.fromShow(library.getPersistedShow(id).first()))
		withTimeout(60.seconds) { nextEpisodes.next.filterNotNull().first() }
	}
}

package com.yonn2222.zapp.data.catalog

import android.app.Application
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.yonn2222.zapp.data.library.DownloadRecord
import com.yonn2222.zapp.data.library.DownloadStatus
import com.yonn2222.zapp.data.library.MediathekRepository
import com.yonn2222.zapp.data.library.PersistedMediathekShow
import com.yonn2222.zapp.data.library.ZappDatabase
import com.yonn2222.zapp.data.profiles.ActiveProfile
import com.yonn2222.zapp.player.VideoInfo
import java.io.IOException
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class)
class VideoPreparerTest {

	@get:Rule
	val temporaryFolder = TemporaryFolder()

	private val source = FakeCatalogSource(Broadcaster.Ard)
	private lateinit var database: ZappDatabase
	private lateinit var library: MediathekRepository
	private lateinit var preparer: VideoPreparer

	@Before
	fun setUp() {
		database = Room.inMemoryDatabaseBuilder(
			ApplicationProvider.getApplicationContext(),
			ZappDatabase::class.java
		).build()
		library = MediathekRepository(database, ActiveProfile(ApplicationProvider.getApplicationContext()))
		preparer = preparerFor(source)
	}

	private fun preparerFor(source: CatalogSource): VideoPreparer {
		val catalog = CatalogRepository(listOf(source), testRowGroups, HomeRowsFile(temporaryFolder.root), { everyChannel })

		return VideoPreparer(catalog, library, testUnitedCatalog(catalog, listOf(source), temporaryFolder.root))
	}

	@After
	fun tearDown() = database.close()

	@Test
	fun onlyAFinishedDownloadIsPlayedWithoutInternet() = runBlocking {
		val video = source.item("a")
		val show = library.getPersistedShow(prepareVideo(video)).first()
		source.error = IOException("offline")

		saveDownload(show, DownloadStatus.DOWNLOADING)
		assertNull(videoInfo(show.id).filePath)
		assertThrows(IOException::class.java) { runBlocking { preparer.prepare(video) } }

		saveDownload(show, DownloadStatus.COMPLETED)
		assertEquals(PlayableVideo.Saved(show.id), preparer.prepare(video))
		assertEquals("file", videoInfo(show.id).filePath)
	}

	@Test
	fun liveStreamsAreNotSaved() = runBlocking {
		val stream = source.item("live").copy(kind = CatalogItemKind.Live)

		val video = preparer.prepare(stream) as PlayableVideo.Live

		assertEquals("Title live", video.videoInfo.title)
		assertEquals(false, video.videoInfo.hasDuration)
		assertNull(library.getPersistedShowByApiId("ard:live").first())
	}

	@Test
	fun seriesContinuesAfterTheLastWatchedEpisode() = runBlocking {
		source.addSeason("Staffel 1", listOf("one", "two"))
		val series = source.item("series").copy(kind = CatalogItemKind.Series)

		val firstId = (preparer.prepare(series) as PlayableVideo.Saved).showId
		library.setPlaybackPosition(firstId, positionMillis = 990, durationMillis = 1000)
		val secondId = (preparer.prepare(series) as PlayableVideo.Saved).showId

		assertEquals("ard:one", library.getPersistedShow(firstId).first().mediathekShow.apiId)
		assertEquals("ard:two", library.getPersistedShow(secondId).first().mediathekShow.apiId)
	}

	@Test
	fun startedDownloadOfASeriesIsPlayedWithoutInternet() = runBlocking {
		source.addSeason("Staffel 1", listOf("one"))
		val series = source.item("series").copy(kind = CatalogItemKind.Series)
		val id = (preparer.prepare(series) as PlayableVideo.Saved).showId
		library.setPlaybackPosition(id, positionMillis = 500, durationMillis = 1000)
		val show = library.getPersistedShow(id).first()
		saveDownload(show, DownloadStatus.COMPLETED)

		val offline = FakeCatalogSource(Broadcaster.Ard).apply { error = IOException("offline") }
		assertEquals(PlayableVideo.Saved(id), preparerFor(offline).prepare(series))
	}

	@Test
	fun episodeKeepsItsSeriesWhenItIsPlayedFromAnotherPlace() = runBlocking {
		source.addSeason("Staffel 1", listOf("one"))
		val series = source.item("series").copy(kind = CatalogItemKind.Series)
		val id = (preparer.prepare(series) as PlayableVideo.Saved).showId

		assertEquals(id, prepareVideo(source.item("one")))

		val show = library.getPersistedShow(id).first().mediathekShow
		assertEquals(listOf("ard:series", "Staffel 1", 1), listOf(show.seriesId, show.seasonTitle, show.episodeNumber))
	}

	@Test
	fun videoIsFinishedAtNinetyFivePercent() = runBlocking {
		val id = prepareVideo(source.item("a"))

		library.setPlaybackPosition(id, positionMillis = 949, durationMillis = 1000)
		assertEquals(false, library.getPersistedShow(id).first().isFinished)

		library.setPlaybackPosition(id, positionMillis = 950, durationMillis = 1000)
		assertEquals(true, library.getPersistedShow(id).first().isFinished)
	}

	private suspend fun saveDownload(show: PersistedMediathekShow, status: DownloadStatus) {
		library.saveDownload(
			DownloadRecord(show.id, downloadedVideoPath = "file", downloadStatus = status)
		)
	}

	private suspend fun prepareVideo(video: CatalogItem) = (preparer.prepare(video) as PlayableVideo.Saved).showId

	private suspend fun videoInfo(id: Int) = VideoInfo.fromShow(library.getPersistedShow(id).first())
}

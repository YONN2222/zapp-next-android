package com.yonn2222.zapp.download

import android.os.Build
import androidx.work.NetworkType
import androidx.work.WorkInfo
import androidx.work.WorkManager
import com.yonn2222.zapp.data.catalog.FakeAnswer
import com.yonn2222.zapp.data.library.DownloadKind
import com.yonn2222.zapp.data.library.DownloadStatus
import com.yonn2222.zapp.data.library.Quality
import com.yonn2222.zapp.data.profiles.FIRST_PROFILE
import java.io.File
import java.io.IOException
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertThrows
import org.junit.Test
import org.robolectric.annotation.Config

class DownloadControllerTest : DownloadTestCase() {

	@Test
	fun pausedDownloadGoesOnWithTheSameFile() = runBlocking {
		val started = startDownload()
		File(started.downloadedVideoPath!!).writeText("part")

		controller.pause(started.id)
		assertEquals(WorkInfo.State.CANCELLED, stateOfWork(started))
		// the end of the work arrives later and must not delete the download
		delay(300.milliseconds)
		assertEquals(DownloadStatus.PAUSED, show(started.id).downloadStatus)

		source.videoUrl = "https://example.com/video.mp4?token=new"
		controller.resume(started.id)

		val resumed = show(started.id)
		assertEquals(DownloadStatus.QUEUED, resumed.downloadStatus)
		assertEquals(started.downloadedVideoPath, resumed.downloadedVideoPath)
		assertEquals("part", File(resumed.downloadedVideoPath!!).readText())
	}

	@Test
	fun downloadStoppedWhileItsSourceIsAskedStaysStopped() = runBlocking<Unit> {
		val stops: List<suspend (Int) -> Unit> = listOf(controller::pause, controller::delete)

		listOf(null, IOException()).forEach { error ->
			stops.forEachIndexed { index, stop ->
				source.videoError = null
				source.beforeVideo = {}
				answer = { FakeAnswer(403) }
				val started = startDownload("$index $error")
				val isAsked = CompletableDeferred<Unit>()
				val mayAnswer = CompletableDeferred<Unit>()
				source.videoError = error
				source.beforeVideo = {
					isAsked.complete(Unit)
					mayAnswer.await()
				}

				letRun(started)
				withTimeout(60.seconds) { isAsked.await() }
				stop(started.id)
				val stopped = show(started.id).downloadRecord
				mayAnswer.complete(Unit)

				delay(300.milliseconds)
				assertEquals(stopped, show(started.id).downloadRecord)
			}
		}
	}

	@Test
	fun spaceForOtherRunningDownloadsIsNotGivenAwayUntilOneOfThemIsPaused() = runBlocking<Unit> {
		val running = startDownload("a")
		// its work still waits, so with its id it would be corrected
		library.saveDownload(
			running.downloadRecord.copy(
				downloadId = 1,
				downloadStatus = DownloadStatus.DOWNLOADING,
				downloadProgress = 50,
				downloadSize = 2_000_000_000
			)
		)
		device.freeBytes = 1_100_000_000

		val second = startDownload("b")
		assertEquals(DownloadStatus.WAITING_FOR_SPACE, second.downloadStatus)

		controller.pause(running.id)
		awaitStatus(second.id, DownloadStatus.QUEUED)
	}

	@Test
	fun anotherVideoIsNeverAppendedToAPausedFile() = runBlocking {
		val started = startDownload()
		File(started.downloadedVideoPath!!).writeText("part")
		controller.pause(started.id)

		source.videoUrl = "https://example.com/other.mp4"
		controller.resume(started.id)

		assertEquals(0, File(show(started.id).downloadedVideoPath!!).length())
	}

	@Test
	fun cancellingInTheNotificationRemovesTheDownloadButKeepsTheProgressOfTheViewer() = runBlocking {
		val started = startDownload()
		library.setPlaybackPosition(started.id, positionMillis = 500, durationMillis = 1000)

		WorkManager.getInstance(context).cancelAllWorkByTag(started.id.toString())

		val removed = withTimeout(60.seconds) {
			library.getPersistedShow(started.id).first { it.downloadStatus == DownloadStatus.NONE }
		}
		assertEquals(500, removed.playbackPosition)
		assertEquals(null, removed.downloadedVideoPath)
	}

	@Test
	fun waitingDownloadNoticesThatMobileDataIsAllowedNow() = runBlocking {
		val waiting = startDownload()
		assertEquals(NetworkType.UNMETERED, networkOfWork(waiting))
		val paused = startDownload("b")
		controller.pause(paused.id)

		settings.downloadsOnlyOnWifi.set(false)

		withTimeout(60.seconds) { while (networkOfWork(waiting) != NetworkType.CONNECTED) delay(20.milliseconds) }
		// the end of the first work arrives later and must not delete the download
		delay(300.milliseconds)
		assertEquals(DownloadStatus.QUEUED, show(waiting.id).downloadStatus)
		assertEquals(waiting.downloadedVideoPath, show(waiting.id).downloadedVideoPath)
		assertEquals(DownloadStatus.PAUSED, show(paused.id).downloadStatus)
	}

	/** There the library cannot run urgent work that waits for free storage. */
	@Test
	@Config(sdk = [Build.VERSION_CODES.M])
	fun downloadDoesNotWaitForStorageOnAndroid6() = runBlocking {
		assertFalse(workOf(startDownload()).constraints.requiresStorageNotLow())
	}

	@Test
	fun twoVideosWithTheSameTitleGetTheirOwnFiles() = runBlocking {
		val first = startDownload("a")
		val second = startDownload("b")

		assertNotEquals(first.downloadedVideoPath, second.downloadedVideoPath)
	}

	@Test
	fun secondProfileJoinsTheDownloadAndTheFileStaysUntilNobodyNeedsIt() = runBlocking {
		val started = startDownload()
		val file = File(started.downloadedVideoPath!!)
		file.writeText("part")

		activeProfile.change("other")
		assertEquals(0, library.getDownloads().first().size)
		val joined = startDownload()

		assertEquals(started.downloadId, joined.downloadId)
		assertEquals(listOf(started.id), library.getDownloads().first().map { it.id })

		controller.delete(started.id)
		assertEquals(0, library.getDownloads().first().size)
		assertEquals("part", file.readText())

		activeProfile.change(FIRST_PROFILE)
		assertEquals(listOf(started.id), library.getDownloads().first().map { it.id })
		controller.delete(started.id)
		assertEquals(false, file.exists())
	}

	@Test
	fun secondProfileStartsWhatTheFirstOneCouldNotStart() = runBlocking {
		source.videoUrl = "https://example.com/video.m3u8"
		isOffline = true
		assertThrows(IOException::class.java) { runBlocking { startDownload() } }

		isOffline = false
		activeProfile.change("other")
		val started = startDownload()

		assertEquals(DownloadStatus.QUEUED, started.downloadStatus)
		activeProfile.change(FIRST_PROFILE)
		assertEquals(0, library.getDownloads().first().size)
	}

	@Test
	fun pausedDownloadOfAnotherProfileGoesOnForBoth() = runBlocking {
		val started = startDownload()
		File(started.downloadedVideoPath!!).writeText("part")
		controller.pause(started.id)

		activeProfile.change("other")
		val joined = startDownload()

		assertEquals(DownloadStatus.QUEUED, joined.downloadStatus)
		assertEquals("part", File(joined.downloadedVideoPath!!).readText())
	}

	@Test
	fun deletedProfileOnlyTakesFilesWithItThatNobodyElseNeeds() = runBlocking {
		val shared = startDownload("a")
		File(shared.downloadedVideoPath!!).writeText("shared")
		activeProfile.change("other")
		startDownload("a")
		val own = startDownload("b")
		File(own.downloadedVideoPath!!).writeText("own")
		activeProfile.change(FIRST_PROFILE)

		controller.deleteAllOf("other")

		assertEquals(true, File(shared.downloadedVideoPath!!).exists())
		assertEquals(false, File(own.downloadedVideoPath!!).exists())
		assertEquals(listOf(shared.id), library.getDownloads().first().map { it.id })
	}

	@Test
	fun videoWithoutFileIsStoredAsStream() = runBlocking {
		source.videoUrl = "https://example.com/video.m3u8"
		val started = startDownload()

		assertEquals(DownloadKind.Stream, started.downloadRecord.downloadKind)
		assertEquals("https://example.com/video.m3u8", StoredStream.fromPath(started.downloadedVideoPath!!)?.address)

		controller.pause(started.id)
		controller.resume(started.id)
		assertEquals(DownloadStatus.QUEUED, show(started.id).downloadStatus)
		assertEquals(started.downloadedVideoPath, show(started.id).downloadedVideoPath)

		controller.delete(started.id)
		assertEquals(DownloadStatus.NONE, show(started.id).downloadStatus)
	}

	@Test
	fun downloadWithoutItsAddressFailsInsteadOfStoppingTheApp() = runBlocking<Unit> {
		val video = source.loadVideo(source.item("a")).copy(apiId = "ard:a", videoUrlHd = "https://example.com/hd.mp4")
		val showId = library.persistOrUpdateShow(video).first().id
		controller.start(showId, Quality.High)
		library.persistOrUpdateShow(video.copy(videoUrlHd = null)).first()

		settings.downloadsOnlyOnWifi.set(false)

		assertEquals(DownloadError.Gone, awaitStatus(showId, DownloadStatus.FAILED).downloadError)
	}

	@Test
	fun missingFileStaysInTheListIfItCanNotBeLoadedAgain() = runBlocking<Unit> {
		val started = startDownload()
		val folder = File(started.downloadedVideoPath!!).parentFile!!
		controller.pause(started.id)
		library.saveDownload(show(started.id).downloadRecord.copy(downloadStatus = DownloadStatus.FILE_MISSING))
		folder.deleteRecursively()
		// nothing can be written into it
		folder.writeText("no folder")

		assertThrows(IOException::class.java) { runBlocking { controller.resume(started.id) } }

		assertEquals(DownloadStatus.FAILED, show(started.id).downloadStatus)
		assertEquals(listOf(started.id), library.getDownloads().first().map { it.id })
	}

	@Test
	fun oldDownloadStaysIfTheNewOneCanNotStart() = runBlocking {
		source.videoUrl = "https://example.com/video.m3u8"
		val started = startDownload()

		isOffline = true
		assertThrows(IOException::class.java) {
			runBlocking { controller.start(started.id, Quality.High) }
		}

		assertEquals(started.downloadId, show(started.id).downloadId)
	}
}

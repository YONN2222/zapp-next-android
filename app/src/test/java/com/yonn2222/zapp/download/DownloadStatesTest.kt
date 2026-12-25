package com.yonn2222.zapp.download

import android.app.Application
import android.os.Environment
import com.yonn2222.zapp.data.catalog.FakeAnswer
import com.yonn2222.zapp.data.catalog.FileMissingException
import com.yonn2222.zapp.data.catalog.PlayableVideo
import com.yonn2222.zapp.data.catalog.VideoPreparer
import com.yonn2222.zapp.data.catalog.testUnitedCatalog
import com.yonn2222.zapp.data.library.DownloadStatus
import com.yonn2222.zapp.data.library.PersistedMediathekShow
import com.yonn2222.zapp.data.profiles.FIRST_PROFILE
import java.io.File
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertThrows
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowEnvironment

/** Every state of a download and how it gets there. */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class)
class DownloadStatesTest : DownloadTestCase() {

	@Test
	fun waitingDownloadSaysWhatItWaitsForAndFollowsTheNetwork() = runBlocking<Unit> {
		device.isConnected = false
		val started = startDownload()
		assertEquals(DownloadStatus.WAITING_FOR_WIFI, started.downloadStatus)

		settings.downloadsOnlyOnWifi.set(false)
		awaitStatus(started.id, DownloadStatus.WAITING_FOR_INTERNET)

		device.isConnected = true
		device.tellAboutNewNetwork()
		awaitStatus(started.id, DownloadStatus.QUEUED)

		device.isMetered = true
		settings.downloadsOnlyOnWifi.set(true)
		awaitStatus(started.id, DownloadStatus.WAITING_FOR_WIFI)
	}

	@Test
	fun fullDeviceIsSaidBeforeTheStartAndItGoesOnWhenThereIsSpace() = runBlocking<Unit> {
		device.freeBytes = 0
		val started = startDownload()
		assertEquals(DownloadStatus.WAITING_FOR_SPACE, started.downloadStatus)

		controller.refresh()
		assertEquals(started.downloadId, show(started.id).downloadId)

		device.freeBytes = 100_000_000_000L
		controller.refresh()
		awaitStatus(started.id, DownloadStatus.QUEUED)
	}

	@Test
	fun deletingOneStartsTheOneThatWaitsForItsSpace() = runBlocking<Unit> {
		val first = startDownload("a")
		device.freeBytes = 0
		val second = startDownload("b")

		device.freeBytes = 100_000_000_000L
		controller.delete(first.id)

		assertEquals(DownloadStatus.QUEUED, show(second.id).downloadStatus)
	}

	@Test
	fun finishedWorkMakesTheDownloadCompleteWithItsSize() = runBlocking<Unit> {
		val done = complete("video")

		assertEquals(5, done.downloadSize)
		assertEquals("video", File(done.downloadedFile!!).readText())
	}

	@Test
	fun failedWorkSaysWhy() = runBlocking<Unit> {
		answer = { FakeAnswer(404) }
		val started = startDownload()

		letRun(started)
		// the source is asked once, the new work fails the same way
		val asked = withTimeout(60.seconds) {
			library.getPersistedShow(started.id).first { it.downloadId != started.downloadId && it.downloadId != 0 }
		}
		letRun(asked)

		val failed = awaitStatus(started.id, DownloadStatus.FAILED)
		assertEquals(DownloadError.Gone, failed.downloadError)
		controller.resume(started.id)
		assertEquals(null, show(started.id).downloadError)
	}

	@Test
	fun workThatFindsTheDeviceFullWaitsAndKeepsThePart() = runBlocking<Unit> {
		val started = startDownload()
		val file = File(started.downloadedVideoPath!!)
		file.writeText("part")
		device.freeBytes = 0

		letRun(started)

		awaitStatus(started.id, DownloadStatus.WAITING_FOR_SPACE)
		assertEquals("part", file.readText())
	}

	@Test
	fun fileDeletedOutsideStaysInTheListAsMissing() = runBlocking<Unit> {
		val done = complete("video")
		val file = File(done.downloadedFile!!)

		file.delete()
		controller.refresh()

		val missing = show(done.id)
		assertEquals(DownloadStatus.FILE_MISSING, missing.downloadStatus)
		assertEquals(null, missing.downloadedFile)
		assertEquals(listOf(done.id), library.getDownloads().first().map { it.id })

		// it comes back, for example with a copy of the files
		file.writeText("video")
		controller.refresh()
		assertEquals(DownloadStatus.COMPLETED, show(done.id).downloadStatus)

		// half a file is no video
		file.writeText("vid")
		controller.refresh()
		assertEquals(DownloadStatus.FILE_MISSING, show(done.id).downloadStatus)

		controller.resume(done.id)
		val again = show(done.id)
		assertEquals(DownloadStatus.QUEUED, again.downloadStatus)
		assertEquals(0, File(again.downloadedVideoPath!!).length())
	}

	@Test
	fun removingAMissingFileRemovesTheEntry() = runBlocking<Unit> {
		val done = complete("video")
		File(done.downloadedFile!!).delete()
		controller.refresh()

		controller.delete(done.id)

		assertEquals(0, library.getDownloads().first().size)
	}

	@Test
	fun fileOnARemovedSdCardStaysComplete() = runBlocking<Unit> {
		val done = complete("video")
		val file = File(done.downloadedFile!!)
		file.delete()
		ShadowEnvironment.setExternalStorageState(file.parentFile, Environment.MEDIA_REMOVED)

		controller.refresh()

		assertEquals(DownloadStatus.COMPLETED, show(done.id).downloadStatus)
	}

	@Test
	fun secondProfileLoadsAMissingFileAgain() = runBlocking<Unit> {
		val done = complete("video")
		File(done.downloadedFile!!).delete()

		activeProfile.change("other")
		val joined = startDownload()

		assertEquals(DownloadStatus.QUEUED, joined.downloadStatus)
		assertNotEquals(done.downloadId, joined.downloadId)
		activeProfile.change(FIRST_PROFILE)
		assertEquals(listOf(done.id), library.getDownloads().first().map { it.id })
	}

	@Test
	fun downloadWhoseWorkIsGoneStartsAgainWithItsPartAfterARestart() = runBlocking<Unit> {
		val started = startDownload()
		File(started.downloadedVideoPath!!).writeText("part")
		library.saveDownload(started.downloadRecord.copy(downloadId = 1, downloadStatus = DownloadStatus.DOWNLOADING))

		createController().startUp()

		val restored = withTimeout(60.seconds) { library.getPersistedShow(started.id).first { it.downloadId != 1 } }
		assertEquals(DownloadStatus.QUEUED, restored.downloadStatus)
		assertEquals("part", File(restored.downloadedVideoPath!!).readText())
	}

	@Test
	fun pausingOneOfTwoLeavesTheOtherAlone() = runBlocking<Unit> {
		val first = startDownload("a")
		val second = startDownload("b")

		controller.pause(first.id)

		assertEquals(DownloadStatus.PAUSED, show(first.id).downloadStatus)
		assertEquals(DownloadStatus.QUEUED, show(second.id).downloadStatus)
	}

	@Test
	fun expiredAddressIsAskedForAgainAndTheDownloadGoesOnWithIt() = runBlocking<Unit> {
		answer = { request ->
			if (request.url.encodedPath.endsWith("new.mp4")) FakeAnswer(200, "video") else FakeAnswer(403)
		}
		val started = startDownload()
		source.videoUrl = "https://example.com/new.mp4"

		letRun(started)
		val asked = withTimeout(60.seconds) {
			library.getPersistedShow(started.id).first {
				it.mediathekShow.videoUrl.endsWith("new.mp4") && it.downloadStatus == DownloadStatus.QUEUED
			}
		}
		// the status is saved shortly before the new work replaces the old one
		withTimeout(60.seconds) {
			while (workOf(asked).id.hashCode() != asked.downloadId) delay(10)
		}
		letRun(asked)

		val done = awaitStatus(started.id, DownloadStatus.COMPLETED)
		assertEquals("video", File(done.downloadedFile!!).readText())
	}

	@Test
	fun finishedDownloadKeepsItsCoverUntilItIsDeleted() = runBlocking<Unit> {
		val done = complete("video")
		val cover = awaitCover(done.id)
		assertEquals(done.mediathekShow.imageUrl, cover.readText())

		controller.delete(done.id)

		assertEquals(null, covers.find(done.id))
	}

	@Test
	fun coverOfAnOldDownloadComesWithTheNetwork() = runBlocking<Unit> {
		val done = complete("video")
		awaitCover(done.id).delete()

		isOffline = true
		covers.keep(done.id, done.mediathekShow.imageUrl)
		assertEquals(null, covers.find(done.id))

		isOffline = false
		controller.refresh()
		awaitCover(done.id)
	}

	@Test
	fun tapOnPlayShowsAMissingFileInsteadOfPlaying() = runBlocking<Unit> {
		val done = complete("video")
		val preparer = VideoPreparer(catalog, library, testUnitedCatalog(catalog, listOf(source), temporaryFolder.root))
		val show = done.mediathekShow
		assertEquals(PlayableVideo.Saved(done.id), preparer.prepare(show, stopAtMissingFile = true))

		File(done.downloadedFile!!).delete()
		controller.checkFiles()

		val missing = assertThrows(FileMissingException::class.java) {
			runBlocking { preparer.prepare(show, stopAtMissingFile = true) }
		}
		assertEquals(show.apiId, missing.libraryId)
	}

	/** The queries name the states by number. */
	@Test
	fun everyStateIsInTheListsItBelongsTo() = runBlocking<Unit> {
		val started = startDownload()
		val gone = setOf(DownloadStatus.NONE, DownloadStatus.CANCELLED, DownloadStatus.REMOVED, DownloadStatus.DELETED)
		val stopped = setOf(DownloadStatus.PAUSED, DownloadStatus.FAILED, DownloadStatus.ADDED)

		DownloadStatus.entries.forEach { status ->
			library.saveDownload(started.downloadRecord.copy(downloadId = 0, downloadStatus = status))

			assertEquals("$status listed", status !in gone, library.getDownloads().first().isNotEmpty())
			assertEquals(
				"$status unfinished",
				status.isUnfinished || status in stopped,
				library.getUnfinishedDownloads().isNotEmpty()
			)
			assertEquals(
				"$status finished",
				status == DownloadStatus.COMPLETED || status == DownloadStatus.FILE_MISSING,
				library.getFinishedDownloads().isNotEmpty()
			)
		}
	}

	private suspend fun complete(content: String): PersistedMediathekShow {
		answer = { FakeAnswer(200, content) }
		val started = startDownload()
		ShadowEnvironment.setExternalStorageState(
			File(started.downloadedVideoPath!!).parentFile,
			Environment.MEDIA_MOUNTED
		)
		letRun(started)
		return awaitStatus(started.id, DownloadStatus.COMPLETED)
	}

	private suspend fun awaitCover(showId: Int): File = withTimeout(60.seconds) {
		while (covers.find(showId) == null) delay(20.milliseconds)
		covers.find(showId)!!
	}
}

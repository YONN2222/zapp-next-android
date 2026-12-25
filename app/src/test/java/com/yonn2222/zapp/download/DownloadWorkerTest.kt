package com.yonn2222.zapp.download

import android.app.Application
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.work.ListenableWorker.Result
import androidx.work.testing.TestListenableWorkerBuilder
import androidx.work.testing.WorkManagerTestInitHelper
import com.yonn2222.zapp.AutoCloseKoinTest
import com.yonn2222.zapp.BuildConfig
import com.yonn2222.zapp.data.catalog.FakeAnswer
import com.yonn2222.zapp.data.catalog.fakeHttpClient
import com.yonn2222.zapp.data.profiles.ActiveProfile
import com.yonn2222.zapp.data.profiles.FIRST_PROFILE
import com.yonn2222.zapp.data.settings.AppSettings
import java.io.File
import java.io.IOException
import kotlin.time.Duration
import kotlin.time.Duration.Companion.hours
import kotlinx.coroutines.runBlocking
import okhttp3.Request
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.koin.core.context.startKoin
import org.koin.core.context.stopKoin
import org.koin.dsl.module
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class)
class DownloadWorkerTest : AutoCloseKoinTest() {

	@get:Rule
	val temporaryFolder = TemporaryFolder()

	private val context = ApplicationProvider.getApplicationContext<Context>()
	private val device = FakeDevice()
	private lateinit var file: File

	@Before
	fun setUp() {
		assumeTrue(BuildConfig.DOWNLOADS_ENABLED)
		WorkManagerTestInitHelper.initializeTestWorkManager(context)
		file = temporaryFolder.newFile("video.mp4")
	}

	@Test
	fun loadsOnlyTheMissingPart() {
		file.writeText("abc")

		val result = load { request ->
			assertEquals("bytes=3-", request.header("Range"))
			FakeAnswer(206, "def")
		}

		assertTrue(result is Result.Success)
		assertEquals("abcdef", file.readText())
	}

	@Test
	fun startsAgainIfTheServerSendsTheWholeFile() {
		file.writeText("abc")

		load { FakeAnswer(200, "abcdef") }

		assertEquals("abcdef", file.readText())
	}

	@Test
	fun fileThatWasAlreadyCompleteIsFinished() {
		file.writeText("abc")

		val result = load { FakeAnswer(416, contentRange = "bytes */3") }

		assertTrue(result is Result.Success)
		assertEquals("abc", file.readText())
	}

	@Test
	fun blockedVideoFailsAtOnceAndLeavesNoFile() {
		file.writeText("abc")

		val result = load { FakeAnswer(403) }

		assertTrue(result is Result.Failure)
		assertEquals(false, file.exists())
	}

	@Test
	fun brokenConnectionNeverDeletesTheLoadedPart() {
		file.writeText("abc")

		assertEquals(Result.retry(), load(tries = 0) { throw IOException() })
		assertTrue(load(tries = 3) { throw IOException() } is Result.Failure)
		assertEquals("abc", file.readText())
	}

	@Test
	fun overloadedServerIsAskedAgain() {
		file.writeText("abc")

		listOf(429, 500, 503).forEach { status ->
			assertEquals(Result.retry(), load { FakeAnswer(status) })
		}
		assertEquals("abc", file.readText())
	}

	@Test
	fun videoThatDoesNotFitIsNotWrittenAndWaits() {
		file.writeText("abc")
		// enough for the reserve, but not for one byte more
		device.freeBytes = 200_000_000

		val result = load { FakeAnswer(206, "def") }

		assertTrue(result.outputData().getBoolean("WaitsForSpace", false))
		assertEquals("abc", file.readText())
	}

	@Test
	fun lastFailureSaysWhyAndKeepsThePart() {
		file.writeText("abc")

		listOf(429, 503).forEach { status ->
			val result = load(tries = 3) { FakeAnswer(status) }

			assertEquals("Connection", result.outputData().getString("Error"))
			assertEquals("abc", file.readText())
		}
	}

	@Test
	fun pageOfAHotelWifiIsNotTheVideo() {
		file.writeText("abc")

		val result = load { FakeAnswer(200, "<html></html>", contentType = "text/html") }

		assertEquals(Result.retry(), result)
		assertEquals("abc", file.readText())
	}

	@Test
	fun partThatDoesNotFitIsThrownAwayAndLoadedOnce() {
		file.writeText("longer than the new file")
		val ranges = mutableListOf<String?>()

		val result = load { request ->
			ranges += request.header("Range")
			if (request.header("Range") != null) FakeAnswer(416, contentRange = "bytes */3") else FakeAnswer(200, "new")
		}

		assertTrue(result is Result.Success)
		assertEquals("new", file.readText())
		assertEquals(listOf("bytes=24-", null), ranges)
	}

	@Test
	fun serverThatStillRefusesFailsInTheEnd() {
		file.writeText("abc")
		var requests = 0

		val result = load(tries = 3) {
			requests++
			FakeAnswer(416)
		}

		assertEquals("Connection", result.outputData().getString("Error"))
		assertEquals(2, requests)
	}

	@Test
	fun serverIsLeftAloneAsLongAsItAsks() {
		val start = System.nanoTime()

		val result = load { FakeAnswer(429, retryAfter = "1") }

		assertEquals(Result.retry(), result)
		assertTrue(System.nanoTime() - start >= 1_000_000_000)
		assertEquals(1.hours, minimumWait(5.hours))
		assertEquals(Duration.ZERO, minimumWait(null))
	}

	@Test
	fun expiredAddressKeepsThePartIfTheSourceCanBeAsked() {
		listOf(403, 404, 410).forEach { status ->
			file.writeText("abc")

			val result = load(mayAskAgain = true) { FakeAnswer(status) }

			assertEquals(true, result.outputData().getBoolean("AsksForAddress", false))
			assertEquals("abc", file.readText())
		}
	}

	private fun Result.outputData() = (this as Result.Failure).outputData

	private fun load(tries: Int = 0, mayAskAgain: Boolean = false, answer: (Request) -> FakeAnswer): Result {
		stopKoin()
		startKoin {
			modules(
				module {
					single { fakeHttpClient(answer) }
					single { device.conditions }
					single { DownloadFiles(context, AppSettings(context, ActiveProfile(context))) }
					single { DownloadNotifications(context, ActiveProfile(context)) { FIRST_PROFILE } }
				}
			)
		}

		val worker = TestListenableWorkerBuilder<DownloadWorker>(context)
			.setInputData(
				DownloadWorker.createInput(1, "https://example.com/video.mp4", file.path, "Title", mayAskAgain)
			)
			.setRunAttemptCount(tries)
			.build()

		return runBlocking { worker.doWork() }
	}
}

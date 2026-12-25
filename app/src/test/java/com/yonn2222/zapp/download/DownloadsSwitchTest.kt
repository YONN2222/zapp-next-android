package com.yonn2222.zapp.download

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.work.ListenableWorker
import androidx.work.testing.TestListenableWorkerBuilder
import androidx.work.testing.WorkManagerTestInitHelper
import com.yonn2222.zapp.AutoCloseKoinTest
import com.yonn2222.zapp.BuildConfig
import com.yonn2222.zapp.data.library.DownloadKind
import com.yonn2222.zapp.data.library.MediathekShow
import com.yonn2222.zapp.data.library.Quality
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assume.assumeFalse
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.koin.test.inject
import org.robolectric.RobolectricTestRunner

/**
 * Run with ZAPP_DOWNLOADS=true and ZAPP_DOWNLOADS=false to cover both kinds of builds.
 */
@RunWith(RobolectricTestRunner::class)
class DownloadsSwitchTest : AutoCloseKoinTest() {

	private val context = ApplicationProvider.getApplicationContext<Context>()
	private val downloadController: DownloadController by inject()

	@Before
	fun setUp() {
		WorkManagerTestInitHelper.initializeTestWorkManager(context)
	}

	@Test
	fun qualitiesAreOnlyOfferedWhenDownloadsAreEnabled() {
		assertEquals(BuildConfig.DOWNLOADS_ENABLED, show("https://a.de/video.mp4").hasAnyDownloadQuality())
	}

	@Test
	fun streamIsOnlyStoredIfThereIsNoFile() {
		assumeTrue(BuildConfig.DOWNLOADS_ENABLED)

		val file = show("https://a.de/video.mp4").copy(hlsUrl = "https://a.de/master.m3u8")
		assertEquals(DownloadKind.File, file.downloadKind)
		assertEquals(listOf(Quality.Medium), file.supportedDownloadQualities)

		val stream = show("https://a.de/master.m3u8?audiotrack=0")
		assertEquals(DownloadKind.Stream, stream.downloadKind)
		assertEquals(Quality.entries, stream.supportedDownloadQualities)
	}

	@Test
	fun streamsAreOnlyOfferedWhenDownloadsAreEnabled() {
		assertEquals(BuildConfig.DOWNLOADS_ENABLED, show("https://a.de/master.m3u8").hasAnyDownloadQuality())
	}

	@Test
	fun startDownloadRefusesToRunWhenDownloadsAreDisabled() {
		assumeFalse(BuildConfig.DOWNLOADS_ENABLED)

		assertThrows(IllegalStateException::class.java) {
			runBlocking { downloadController.start(1, Quality.Medium) }
		}
	}

	@Test
	fun jobOfAnOlderBuildDoesNotRunWhenDownloadsAreDisabled() {
		assumeFalse(BuildConfig.DOWNLOADS_ENABLED)

		val worker = TestListenableWorkerBuilder<DownloadWorker>(context).build()

		assertEquals(ListenableWorker.Result.failure(), runBlocking { worker.doWork() })
	}

	private fun show(videoUrl: String): MediathekShow {
		return MediathekShow(apiId = "1", title = "Title", channel = "ARD", videoUrl = videoUrl)
	}
}

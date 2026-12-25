package com.yonn2222.zapp.player

import android.app.Application
import android.net.ConnectivityManager
import androidx.core.content.getSystemService
import androidx.media3.common.PlaybackException
import androidx.media3.common.PlaybackException.ERROR_CODE_IO_BAD_HTTP_STATUS
import androidx.media3.common.PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_FAILED
import androidx.test.core.app.ApplicationProvider
import androidx.work.testing.WorkManagerTestInitHelper
import com.yonn2222.zapp.di.KoinModules
import org.junit.After
import org.junit.Assert.assertNotSame
import org.junit.Assert.assertSame
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.koin.android.ext.koin.androidContext
import org.koin.core.context.startKoin
import org.koin.core.context.stopKoin
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowNetwork

@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class)
class ConnectionLostTest {

	private val context = ApplicationProvider.getApplicationContext<Application>()
	private lateinit var player: Player

	@Before
	fun setUp() {
		WorkManagerTestInitHelper.initializeTestWorkManager(context)
		player = startKoin {
			androidContext(context)
			modules(KoinModules.AppModule)
		}.koin.get()
		player.load(VideoInfo(title = "Film", url = "", filePath = "/storage/film.mp4", hasDuration = true))
		idle()
		player.output.value.play()
		// the file does not exist, that must not replace the errors of the tests later
		waitUntil { player.error.value != null }
	}

	@After
	fun tearDown() {
		player.destroy()
		stopKoin()
	}

	@Test
	fun theVideoGoesOnWhenTheConnectionIsBack() {
		val error = failWith(ERROR_CODE_IO_NETWORK_CONNECTION_FAILED)

		connect()

		// it was tried again
		waitUntil { player.error.value !== error }
		assertNotSame(error, player.error.value)
	}

	@Test
	fun aPausedVideoStaysPaused() {
		player.output.value.pause()
		val error = failWith(ERROR_CODE_IO_NETWORK_CONNECTION_FAILED)

		connect()

		assertSame(error, player.error.value)
	}

	@Test
	fun otherErrorsStay() {
		val error = failWith(ERROR_CODE_IO_BAD_HTTP_STATUS)

		connect()

		assertSame(error, player.error.value)
	}

	private fun failWith(errorCode: Int): PlayerError {
		val lastError = player.error.value
		player.onPlayerError(PlaybackException(null, null, errorCode))
		waitUntil { player.error.value !== lastError }
		return player.error.value!!
	}

	private fun connect() {
		shadowOf(context.getSystemService<ConnectivityManager>()).networkCallbacks.toList().forEach { it.onAvailable(ShadowNetwork.newInstance(1)) }
		idle()
	}

	/** The player and the database work on other threads. */
	private fun waitUntil(isDone: () -> Boolean) {
		val deadline = System.currentTimeMillis() + 60_000
		idle()
		while (!isDone() && System.currentTimeMillis() < deadline) {
			Thread.sleep(10)
			idle()
		}
	}

	private fun idle() = shadowOf(context.mainLooper).idle()
}

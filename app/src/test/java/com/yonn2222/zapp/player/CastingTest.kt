package com.yonn2222.zapp.player

import android.app.Application
import androidx.media3.common.Player.STATE_IDLE
import androidx.media3.exoplayer.ExoPlayer
import androidx.test.core.app.ApplicationProvider
import androidx.work.testing.WorkManagerTestInitHelper
import com.yonn2222.zapp.R
import com.yonn2222.zapp.di.KoinModules
import java.io.IOException
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import okhttp3.OkHttpClient
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.koin.android.ext.koin.androidContext
import org.koin.core.context.startKoin
import org.koin.core.context.stopKoin
import org.koin.dsl.module
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class)
class CastingTest {

	private val context = ApplicationProvider.getApplicationContext<Application>()
	private val casting = FakeCasting()
	private val video = VideoInfo(
		title = "Film",
		url = "https://example.com/master.m3u8",
		fileUrl = "https://example.com/film.mp4",
		filePath = "/storage/film.mp4",
		hasDuration = true
	)
	private lateinit var television: ExoPlayer
	private lateinit var player: Player

	@Before
	fun setUp() {
		WorkManagerTestInitHelper.initializeTestWorkManager(context)
		val koin = startKoin {
			androidContext(context)
			modules(
				KoinModules.AppModule,
				module { single { OkHttpClient.Builder().addInterceptor { throw IOException("offline") }.build() } }
			)
		}.koin
		television = ExoPlayer.Builder(context).build()
		player = with(koin) {
			Player(context, get(), get(), get(), get(), get(), get(), get(), get(), get(), get(), get(), get(), casting)
		}
		player.load(video)
		idle()
	}

	@After
	fun tearDown() {
		player.destroy()
		television.release()
		stopKoin()
	}

	@Test
	fun theTelevisionGoesOnAtTheSamePlaceWithTheStreamInsteadOfTheDownload() {
		val phone = player.output.value
		phone.seekTo(60_000)
		phone.play()

		connect()

		assertSame(television, player.output.value)
		assertEquals(video.url, playedAddress())
		assertEquals(60_000, television.currentPosition)
		assertTrue(television.playWhenReady)
		assertSame(television, player.mediaSession.player)
		assertEquals(STATE_IDLE, phone.playbackState)
		assertEquals(0, phone.mediaItemCount)
	}

	@Test
	fun afterCastingThePhoneIsPausedAtThePlaceOfTheTelevision() {
		connect()
		television.play()
		television.seekTo(90_000)

		casting.session.value = null
		idle()

		assertFalse(player.isCasting)
		assertEquals(90_000, player.output.value.currentPosition)
		assertEquals(video.filePath, playedAddress())
		assertFalse(player.output.value.playWhenReady)
	}

	@Test
	fun theFileIsPlayedWhenTheTelevisionCanNotPlayTheStream() {
		connect()

		casting.results.tryEmit(CastResult.Failed)
		idle()
		assertEquals(video.fileUrl, playedAddress())
		assertNull(player.error.value)

		casting.results.tryEmit(CastResult.Failed)
		idle()
		assertEquals(PlayerError(R.string.error_stream_unknown), player.error.value)
	}

	@Test
	fun castingEndsWithTheLastVideoAndWhenTheProfileChanges() {
		connect()

		casting.results.tryEmit(CastResult.Ended)
		idle()
		assertEquals(1, casting.disconnects)

		player.close()
		assertEquals(2, casting.disconnects)
	}

	private fun connect() {
		casting.session.value = CastSession("Wohnzimmer", television)
		idle()
	}

	private fun playedAddress() = player.output.value.currentMediaItem?.localConfiguration?.uri?.toString()

	private fun idle() = shadowOf(context.mainLooper).idle()
}

private class FakeCasting : Casting {
	override val devices = MutableStateFlow(emptyList<CastDevice>())
	override val session = MutableStateFlow<CastSession?>(null)
	override val results = MutableSharedFlow<CastResult>(extraBufferCapacity = 1)
	var disconnects = 0

	override fun startSearch() = Unit
	override fun stopSearch() = Unit
	override fun connect(device: CastDevice) = Unit
	override fun disconnect() { disconnects++ }
	override fun release() = Unit
}

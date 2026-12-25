package com.yonn2222.zapp.player

import android.app.Application
import android.os.Looper
import androidx.media3.common.C
import androidx.media3.common.Format
import androidx.media3.common.MimeTypes
import androidx.media3.common.Player
import androidx.media3.common.SimpleBasePlayer
import androidx.media3.common.TrackGroup
import androidx.media3.common.TrackSelectionParameters
import androidx.media3.common.Tracks
import androidx.test.core.app.ApplicationProvider
import androidx.work.testing.WorkManagerTestInitHelper
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture
import com.yonn2222.zapp.di.KoinModules
import java.io.IOException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import okhttp3.OkHttpClient
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.koin.android.ext.koin.androidContext
import org.koin.core.Koin
import org.koin.core.context.startKoin
import org.koin.core.context.stopKoin
import org.koin.dsl.module
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, qualifiers = "de")
class ChosenLanguagesTest {

	private val context = ApplicationProvider.getApplicationContext<Application>()
	private val film = VideoInfo(title = "Film", url = "https://example.com/film.m3u8")
	private val chosen = ChosenLanguages()
	private lateinit var koin: Koin

	@Before
	fun setUp() {
		WorkManagerTestInitHelper.initializeTestWorkManager(context)
		koin = startKoin {
			androidContext(context)
			modules(
				KoinModules.AppModule,
				module { single { OkHttpClient.Builder().addInterceptor { throw IOException("offline") }.build() } }
			)
		}.koin
	}

	@After
	fun tearDown() = stopKoin()

	/** The player ends when the screen is switched off, a new one goes on with the video. */
	@Test
	fun theChoiceBelongsToTheVideoAndNotToThePlayer() {
		val first = playInNewPlayer(film)
		assertEquals(listOf("Deutsch", "Aus"), selected(first))

		first.options.value.audio.single { it.label == "Englisch" }.select()
		first.options.value.subtitles.single { it.label == "Französisch" }.select()
		idle()
		assertEquals(listOf("Englisch", "Französisch"), selected(first))

		assertEquals(listOf("Englisch", "Französisch"), selected(playInNewPlayer(film)))
		assertEquals(listOf("Deutsch", "Aus"), selected(playInNewPlayer(film.copy(url = "https://example.com/other.m3u8"))))
		assertEquals(listOf("Deutsch", "Aus"), selected(playInNewPlayer(film)))
	}

	private fun playInNewPlayer(video: VideoInfo): PlayerLanguages {
		val languages = PlayerLanguages(
			context, MutableStateFlow(FakePlayer()), koin.get(), koin.get(), chosen, CoroutineScope(Dispatchers.Main.immediate)
		) {}
		languages.reset(video)
		idle()
		return languages
	}

	private fun selected(languages: PlayerLanguages): List<String> {
		val options = languages.options.value
		return (options.audio + options.subtitles).filter { it.isSelected }.map { it.label }
	}

	private fun idle() = shadowOf(context.mainLooper).idle()
}

/** Has German and English sound and French subtitles, and selects them like a real player. */
private class FakePlayer : SimpleBasePlayer(Looper.getMainLooper()) {

	private var parameters = TrackSelectionParameters.DEFAULT
	private val formats = listOf(
		format(MimeTypes.AUDIO_AAC, "de"), format(MimeTypes.AUDIO_AAC, "en"), format(MimeTypes.TEXT_VTT, "fr")
	)

	override fun getState(): State = State.Builder()
		.setAvailableCommands(Player.Commands.Builder().addAllCommands().build())
		.setTrackSelectionParameters(parameters)
		.setPlaylist(listOf(MediaItemData.Builder("film").setTracks(Tracks(formats.map(::toGroup))).build()))
		.build()

	override fun handleSetTrackSelectionParameters(newParameters: TrackSelectionParameters): ListenableFuture<*> {
		parameters = newParameters
		return Futures.immediateVoidFuture()
	}

	private fun toGroup(format: Format): Tracks.Group {
		val group = TrackGroup(format.language!!, format)
		val chosenGroup = parameters.overrides.keys.find { it.type == group.type }
		val isSelected = when {
			group.type in parameters.disabledTrackTypes -> false
			chosenGroup != null -> chosenGroup == group
			else -> group.type == C.TRACK_TYPE_AUDIO && format.language == "de"
		}
		return Tracks.Group(group, false, intArrayOf(C.FORMAT_HANDLED), booleanArrayOf(isSelected))
	}

	private fun format(mimeType: String, language: String) =
		Format.Builder().setSampleMimeType(mimeType).setLanguage(language).build()
}

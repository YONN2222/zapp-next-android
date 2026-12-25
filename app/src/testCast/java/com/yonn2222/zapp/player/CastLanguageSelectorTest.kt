package com.yonn2222.zapp.player

import android.app.Application
import androidx.media3.common.C
import androidx.media3.common.Format
import androidx.media3.common.MimeTypes
import androidx.media3.common.TrackGroup
import androidx.media3.common.TrackSelectionOverride
import androidx.media3.common.TrackSelectionParameters
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class)
class CastLanguageSelectorTest {

	private val video = group("video", MimeTypes.VIDEO_H264, null)
	private val german = group("german", MimeTypes.AUDIO_AAC, "de-DE")
	private val french = group("french", MimeTypes.AUDIO_AAC, "fr")
	private val germanText = group("germanText", MimeTypes.TEXT_VTT, "de")
	private val frenchText = group("frenchText", MimeTypes.TEXT_VTT, "fr")
	private val all = listOf(video, french, german, frenchText, germanText)
	private val default = TrackSelectionParameters.DEFAULT

	@Test
	fun thePreferredLanguagesReplaceWhatTheTelevisionChose() {
		val parameters = default.buildUpon().setPreferredAudioLanguage("deu").setPreferredTextLanguage("deu").build()

		assertEquals(setOf(video, german, germanText), chooseTracks(all, setOf(video, french, frenchText), parameters))
	}

	@Test
	fun withoutAWishTheSoundStaysAndSubtitlesAreOff() {
		assertEquals(setOf(video, french), chooseTracks(all, setOf(video, french, frenchText), default))
	}

	@Test
	fun theChoiceInThePanelIsStrongerThanThePreferredLanguage() {
		val parameters = default.buildUpon()
			.setPreferredAudioLanguage("deu")
			.setPreferredTextLanguage("deu")
			.addOverride(TrackSelectionOverride(french, 0))
			.addOverride(TrackSelectionOverride(frenchText, 0))
			.build()

		assertEquals(setOf(video, french, frenchText), chooseTracks(all, setOf(video, german), parameters))
	}

	@Test
	fun switchedOffSubtitlesStayOff() {
		val parameters = default.buildUpon()
			.setPreferredTextLanguage("deu")
			.setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true)
			.build()

		assertEquals(setOf(video, german), chooseTracks(all, setOf(video, german, germanText), parameters))
	}

	private fun group(id: String, mimeType: String, language: String?) =
		TrackGroup(id, Format.Builder().setSampleMimeType(mimeType).setLanguage(language).build())
}

package com.yonn2222.zapp.player

import android.app.Application
import androidx.test.core.app.ApplicationProvider
import com.google.android.gms.cast.MediaMetadata
import com.google.android.gms.cast.MediaTrack
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class)
class CastItemConverterTest {

	private val converter = CastItemConverter()

	@Test
	fun theTelevisionLearnsTheKindOfVideoAndItsSubtitles() {
		val video = VideoInfo(
			title = "Folge 3",
			url = "https://example.com/master.m3u8",
			subtitles = listOf(VideoSubtitle("https://example.com/subtitles.vtt", VideoInfo.LANGUAGE_GERMAN))
		)

		val info = convert(video, video.url)
		val track = info.mediaTracks!!.single()

		assertEquals("https://example.com/master.m3u8", info.contentUrl)
		assertEquals("application/x-mpegURL", info.contentType)
		assertEquals("Folge 3", info.metadata!!.getString(MediaMetadata.KEY_TITLE))
		assertEquals("https://example.com/subtitles.vtt", track.contentId)
		assertEquals("text/vtt", track.contentType)
		assertEquals(MediaTrack.TYPE_TEXT, track.type)
	}

	@Test
	fun aFileIsNoStream() {
		val video = VideoInfo(title = "Film", url = "https://example.com/film.mp4")

		assertEquals("video/mp4", convert(video, video.url).contentType)
		assertNull(convert(video, video.url).mediaTracks?.firstOrNull())
	}

	@Test
	fun theTelevisionLearnsThatArteUsesOtherPieces() {
		val arte = VideoInfo(title = "Film", url = "https://manifest-arte.akamaized.net/api/manifest/film.m3u8")
		val ard = VideoInfo(title = "Film", url = "https://example.com/film.m3u8")

		assertEquals("fmp4", convert(arte, arte.url).hlsVideoSegmentFormat)
		assertNull(convert(ard, ard.url).hlsVideoSegmentFormat)
	}

	private fun convert(video: VideoInfo, url: String) =
		converter.toMediaQueueItem(video.toMediaItem(ApplicationProvider.getApplicationContext(), url)).media!!
}

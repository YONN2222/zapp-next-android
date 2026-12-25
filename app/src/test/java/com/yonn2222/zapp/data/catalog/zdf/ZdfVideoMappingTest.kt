package com.yonn2222.zapp.data.catalog.zdf

import com.yonn2222.zapp.BuildConfig
import com.yonn2222.zapp.data.catalog.AgeBlockedException
import com.yonn2222.zapp.data.library.DownloadKind
import org.joda.time.LocalTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.io.IOException

class ZdfVideoMappingTest {

	private val video = graphQlFixture("video", "videoByCanonical", ZdfVideo::class.java)

	@Test
	fun showHasAllFields() {
		val show = video.toShow(parsePtmd(fixture("ptmd-vod")))

		assertEquals("ZDF", show.channel)
		assertEquals("Das Traumschiff", show.topic)
		assertEquals("Bangkok", show.title)
		assertEquals("5302", show.duration)
		assertEquals(1795374900, show.timestamp)
		assertEquals("https://www.zdf.de/video/serien/das-traumschiff-104/bangkok-112", show.websiteUrl)
		assertTrue(show.subtitleUrl!!.endsWith(".vtt"))
		assertTrue(show.hlsUrl!!.contains("master.m3u8"))
	}

	@Test
	fun qualitiesAreChosenByResolution() {
		val ptmd = parsePtmd(fixture("ptmd-vod"))

		val show = video.toShow(ptmd)

		val heights = ptmd.priorityList!!
			.flatMap { it!!.formitaeten!! }
			.filter { it!!.mimeType == "video/mp4" }
			.flatMap { it!!.qualities!! }
			.associate { quality ->
				quality!!.audio!!.tracks!!.first { it!!.audioClass == "main" }!!.uri to quality.highestVerticalResolution
			}
		assertEquals(540, heights[show.videoUrl])
		assertEquals(1080, heights[show.videoUrlHd])
		// there is nothing smaller than the normal quality
		assertNull(show.videoUrlLow)
	}

	@Test
	fun everyVideoCanBeDownloadedAndWithoutFilesTheStreamIsStored() {
		assumeTrue(BuildConfig.DOWNLOADS_ENABLED)
		val ptmd = fixture("ptmd-vod")
		assertEquals(DownloadKind.File, video.toShow(parsePtmd(ptmd)).copy(apiId = "zdf:1").downloadKind)

		val onlyStream = video.toShow(parsePtmd(ptmd.replace("video/mp4", "video/other"))).copy(apiId = "zdf:1")
		assertEquals(DownloadKind.Stream, onlyStream.downloadKind)
		assertEquals(onlyStream.hlsUrl, onlyStream.streamToStore)
	}

	@Test
	fun qualityNamesRankFilesWithoutResolution() {
		val ptmd = fixture("ptmd-kika")
			.replace("http://kika-progressive", "https://kika-progressive")

		val show = video.toShow(parsePtmd(ptmd))

		assertTrue(show.videoUrl.contains("087bde46997e"))
		assertTrue(show.videoUrlLow!!.contains("6b00429f6b07"))
		assertNull(show.videoUrlHd)
	}

	@Test
	fun plainHttpFilesAreNotUsed() {
		val show = video.toShow(parsePtmd(fixture("ptmd-kika")))

		assertTrue(show.videoUrl.startsWith("https://"))
		assertEquals(show.hlsUrl, show.videoUrl)
		assertNull(show.videoUrlHd)
	}

	@Test
	fun durationFallsBackToTheMillisecondsOfTheStreams() {
		val show = video.copy(currentMedia = null).toShow(parsePtmd(fixture("ptmd-vod")))

		assertEquals("5302", show.duration)
	}

	@Test
	fun videoWithoutStreamFails() {
		assertThrows(IOException::class.java) {
			video.toShow(parsePtmd("{}"))
		}
	}

	@Test
	fun blockedVideoSaysFromWhenOn() {
		for ((fsk, hour) in listOf("fsk12" to 20, "fsk16" to 22, "fsk18" to 23)) {
			val blocked = video.copy(availability = ZdfAvailability(true, ZdfVodAvailability(null, fsk)))

			val exception = assertThrows(AgeBlockedException::class.java) { blocked.checkAge() }

			assertEquals(LocalTime(hour, 0), exception.availableFrom)
		}
		video.checkAge()
	}
}

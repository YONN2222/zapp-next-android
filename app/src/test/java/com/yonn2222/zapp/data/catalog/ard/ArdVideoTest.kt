package com.yonn2222.zapp.data.catalog.ard

import com.yonn2222.zapp.data.catalog.AgeBlockedException
import com.yonn2222.zapp.data.catalog.Broadcaster
import com.yonn2222.zapp.data.catalog.CatalogItem
import com.yonn2222.zapp.data.catalog.CatalogItemKind
import com.yonn2222.zapp.data.catalog.GeoBlockedException
import org.joda.time.LocalTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class ArdVideoTest {

	private val item = CatalogItem("abc", Broadcaster.Ard, CatalogItemKind.Video, "Titel")
	private val episode = fixture("ard-item-episode", ArdPage::class.java)

	@Test
	fun showUsesStandardAudioOnly() {
		val show = toShow(episode, item)

		assertTrue(show.hlsUrl!!.endsWith("master.m3u8"))
		assertTrue(show.videoUrl.endsWith("640x360-50p-1200kbit.mp4"))
		// the only 1080p file is the audio description
		assertNull(show.videoUrlHd)
		assertNull(show.videoUrlLow)
		assertTrue(show.subtitleUrl!!.endsWith(".vtt"))
		assertEquals("Babylon Berlin", show.topic)
		assertEquals("2313", show.duration)
		assertEquals("ARD", show.channel)
		assertEquals("ard:abc", show.apiId)
		assertEquals("https://www.ardmediathek.de/video/abc", show.websiteUrl)
		assertEquals(1789841700, show.timestamp)
	}

	@Test
	fun qualitiesAreChosenByWidth() {
		val page = withMedia(mp4(1920), mp4(640), mp4(1280), mp4(960))

		val show = toShow(page, item)

		assertEquals("https://a.de/640.mp4", show.videoUrlLow)
		assertEquals("https://a.de/960.mp4", show.videoUrl)
		assertEquals("https://a.de/1920.mp4", show.videoUrlHd)
		assertNull(show.hlsUrl)
	}

	@Test
	fun germanFilesWinOverOtherLanguages() {
		val german = mp4(960).copy(audios = listOf(ArdAudio("standard", "deu")))
		val english = mp4(1920).copy(audios = listOf(ArdAudio("standard", "eng")))
		val original = mp4(1280).copy(audios = listOf(ArdAudio("standard", "ov")))

		val show = toShow(withMedia(original, german, english), item)
		val foreignShow = toShow(withMedia(english), item)

		assertEquals("https://a.de/960.mp4", show.videoUrl)
		assertNull(show.videoUrlHd)
		assertEquals("https://a.de/1920.mp4", foreignShow.videoUrl)
	}

	@Test
	fun liveStreamWithoutMp4PlaysTheHlsStream() {
		val show = toShow(fixture("ard-item-live", ArdPage::class.java), item)

		assertEquals(show.hlsUrl, show.videoUrl)
		assertNull(show.duration)
	}

	@Test
	fun unencryptedStreamsAreNotUsed() {
		val page = withMedia(mp4(640).copy(url = "http://a.de/640.mp4"))

		assertThrows(GeoBlockedException::class.java) { toShow(page, item) }
	}

	@Test
	fun ageBlockedVideoTellsWhenItCanBePlayed() {
		val film = fixture("ard-item-fsk16", ArdPage::class.java)
		val player = film.widgets!!.first()
		val blocked = film.copy(widgets = listOf(player.copy(blockedByFsk = true)))

		val error = assertThrows(AgeBlockedException::class.java) { toShow(blocked, item) }

		assertEquals(LocalTime(22, 0), error.availableFrom)
	}

	@Test
	fun blockedVideoWithoutStreamsUsesTheRatingText() {
		val player = ArdWidget(type = "player_ondemand", blockedByFsk = true)
		val page = ArdPage(widgets = listOf(player), fskRating = "FSK18")

		val error = assertThrows(AgeBlockedException::class.java) { toShow(page, item) }

		assertEquals(LocalTime(23, 0), error.availableFrom)
	}

	private fun mp4(width: Int): ArdMedia {
		return ArdMedia("https://a.de/$width.mp4", "video/mp4", width, listOf(ArdAudio("standard")))
	}

	private fun withMedia(vararg media: ArdMedia): ArdPage {
		val playback = ArdPlayback(
			streams = listOf(ArdStream("main", media.toList())),
			isGeoBlocked = true
		)
		val player = ArdWidget(type = "player_ondemand", mediaCollection = ArdMediaCollection(playback))

		return ArdPage(widgets = listOf(player))
	}
}

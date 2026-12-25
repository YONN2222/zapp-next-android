package com.yonn2222.zapp.data.catalog.arte

import com.yonn2222.zapp.data.catalog.AgeBlockedException
import com.yonn2222.zapp.data.catalog.GeoBlockedException
import java.io.IOException
import org.joda.time.DateTime
import org.joda.time.LocalTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

private const val ID = "133185-001-A"

private fun stream(url: String, slot: Int, audio: String, subtitle: String, description: Boolean = false) =
	ArtePlayerStream(url, slot, listOf(ArtePlayerVersion(audio, subtitle, description)))

private fun config(
	streams: List<ArtePlayerStream> = listOf(stream("https://a.m3u8", 1, "de", "und")),
	restrictedArea: Boolean = false,
	timeSlot: ArtePlayerTimeSlot? = null,
	title: String? = "Title"
) = ArtePlayerConfig(
	ArtePlayerData(
		ArtePlayerAttributes(
			metadata = ArtePlayerMetadata(title, null, null, null, null, null),
			rights = null,
			restriction = ArtePlayerRestriction(ArtePlayerGeoblocking(restrictedArea, userCountryCode = "US"), timeSlot),
			streams = streams
		)
	)
)

class ArteVideoMappingTest {

	private val now = DateTime.parse("2026-12-23T12:00:00+01:00")

	@Test
	fun showOfTheFixture() {
		val show = toShow(ID, readFixture("arte-player-config.json", ArtePlayerConfig::class.java), now)

		assertEquals("Konfliktzone – Globale Krisen kurz erklärt", show.topic)
		assertEquals("Kuba: Eskalation in der Karibik?", show.title)
		assertEquals("ARTE", show.channel)
		assertEquals("1740", show.duration)
		assertEquals(DateTime.parse("2026-12-22T04:00:00Z").millis / 1000, show.timestamp.toLong())
		assertEquals(ID, show.websiteUrl!!.split("/")[5])
		assertEquals(show.videoUrl, show.hlsUrl)
		assertEquals(true, show.videoUrl.startsWith("https://") && show.videoUrl.endsWith("$ID.m3u8"))
		assertEquals(show.videoUrl, show.streamToStore)
	}

	@Test
	fun germanAudioIsPreferredOverGermanSubtitlesAndTheMainVersion() {
		val original = stream("https://original.m3u8", 1, "hr", "en")
		val subtitled = stream("https://subtitled.m3u8", 2, "hr", "de")
		val description = stream("https://description.m3u8", 3, "de", "und", description = true)
		val german = stream("https://german.m3u8", 4, "de", "und")

		val all = listOf(original, subtitled, description, german)

		assertEquals("https://german.m3u8", toShow(ID, config(all), now).videoUrl)
		assertEquals("https://subtitled.m3u8", toShow(ID, config(all - german - description), now).videoUrl)
		assertEquals("https://original.m3u8", toShow(ID, config(listOf(original)), now).videoUrl)
	}

	@Test
	fun geoBlockedVideoIsReported() {
		assertThrows(GeoBlockedException::class.java) {
			toShow(ID, config(restrictedArea = true), now)
		}
	}

	@Test
	fun videoWithAgeRatingIsOnlyPlayableInItsTimeSlot() {
		val slot = ArtePlayerTimeSlot("2026-12-23T22:00:00+01:00", "2026-12-24T05:59:59+01:00")

		val exception = assertThrows(AgeBlockedException::class.java) {
			toShow(ID, config(timeSlot = slot), now)
		}

		assertEquals(LocalTime(22, 0), exception.availableFrom)
		toShow(ID, config(timeSlot = slot), DateTime.parse("2026-12-24T01:00:00+01:00"))
	}

	@Test
	fun missingStreamTitleOrDataIsAnError() {
		assertThrows(IOException::class.java) { toShow(ID, config(streams = emptyList()), now) }
		assertThrows(IOException::class.java) { toShow(ID, config(title = null), now) }
		assertThrows(IOException::class.java) { toShow(ID, ArtePlayerConfig(null), now) }
	}
}

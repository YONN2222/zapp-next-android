package com.yonn2222.zapp.widget

import com.yonn2222.zapp.data.library.MediathekShow
import com.yonn2222.zapp.data.library.PersistedMediathekShow
import com.yonn2222.zapp.data.live.channels.ChannelModel
import com.yonn2222.zapp.data.live.program.ProgramShow
import org.joda.time.DateTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class WidgetContentTest {

	private val now = DateTime.parse("2026-12-24T20:00:00+01:00")

	@Test
	fun takesTheTwoVideosWatchedLast() {
		val tiles = startedTiles(listOf(started("a"), started("b"), started("c")))

		assertEquals(listOf("a", "b"), tiles.map { it.id })
		assertEquals(0.25f, tiles.first().progress)
		assertEquals(45, tiles.first().remainingMinutes)
	}

	@Test
	fun keepsTheOrderOfTheUserWithOneRegionalVariant() {
		val channels = channels("arte", "ndr_hh", "ndr_sh", "das_erste", "zdf")

		val result = widgetChannels(channels, regions = setOf("ndr_sh"))

		assertEquals(listOf("arte", "ndr_sh", "das_erste"), result.map { it.id })
	}

	@Test
	fun anEndedShowGivesWayToTheNextOne() {
		val shows = mapOf("zdf" to listOf(show("News", -15, 0), show("Film", 0, 90)))

		val line = channelLines(channels("zdf"), shows, now).single()

		assertEquals("Film", line.title)
		assertEquals(now.plusMinutes(90), line.end)
	}

	@Test
	fun nothingIsShownAfterTheStoredProgrammeHasEnded() {
		val shows = mapOf("zdf" to listOf(show("News", -60, -1)))

		val line = channelLines(channels("zdf"), shows, now).single()

		assertNull(line.title)
		assertNull(line.end)
		assertNull(nextChange(channels("zdf"), shows, now))
	}

	@Test
	fun changesAtTheFirstEndOfTheShownChannels() {
		val shows = mapOf(
			"zdf" to listOf(show("Film", -10, 45)),
			"arte" to listOf(show("Doku", -10, 30)),
			"kika" to listOf(show("Not shown", -10, 20))
		)

		assertEquals(now.plusMinutes(30), nextChange(channels("zdf", "arte"), shows, now))
	}

	@Test
	fun doesNotChangeMoreOftenThanEveryQuarterOfAnHour() {
		val shows = mapOf("zdf" to listOf(show("Short", -10, 2)))

		assertEquals(now.plusMinutes(15), nextChange(channels("zdf"), shows, now))
	}

	private fun started(id: String) = PersistedMediathekShow(
		playbackPosition = 15 * 60_000L,
		videoDuration = 60 * 60_000L,
		mediathekShow = MediathekShow(apiId = id, title = id, channel = "ARD", videoUrl = "")
	)

	private fun channels(vararg ids: String) = ids.map { ChannelModel(it, it, null, "", 0, 0) }

	private fun show(title: String, fromMinutes: Int, toMinutes: Int) =
		ProgramShow(title, null, now.plusMinutes(fromMinutes), now.plusMinutes(toMinutes), null)
}

package com.yonn2222.zapp.data.live.program

import org.joda.time.DateTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ProgramShowTest {

	private val start = DateTime.parse("2026-12-24T20:15:00+01:00")
	private val show = ProgramShow("Tatort", null, start, start.plusMinutes(90), null)

	@Test
	fun startedMinutesCount() {
		assertEquals(90, show.remainingMinutes(start))
		assertEquals(1, show.remainingMinutes(start.plusMinutes(89).plusSeconds(1)))
		assertEquals(0, show.remainingMinutes(start.plusMinutes(91)))
	}

	@Test
	fun progressStaysBetweenStartAndEnd() {
		assertEquals(0.5f, show.progressAt(start.plusMinutes(45))!!, 0.001f)
		assertEquals(1f, show.progressAt(start.plusMinutes(100))!!, 0.001f)
		assertNull(show.copy(start = null).progressAt(start))
		assertNull(show.copy(end = start).progressAt(start))
	}
}

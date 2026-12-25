package com.yonn2222.zapp.data.catalog

import org.junit.Assert.assertEquals
import org.junit.Test

class EpisodeTitleTest {

	@Test
	fun theSeriesIsLeftOutAtTheStart() {
		assertEquals("Vom 06.12.2026", "Die Sendung mit der Maus vom 06.12.2026".withoutSeries("Die Sendung mit der Maus"))
		assertEquals(
			"Spezial: Alex und der Mondstaub",
			"Die Sendung mit der Maus Spezial: Alex und der Mondstaub".withoutSeries("Die Sendung mit der Maus ")
		)
		assertEquals("Borowski und der Wal", "TATORT: Borowski und der Wal".withoutSeries("Tatort"))
		assertEquals("Kasperl & Co.: Die Mausefalle", "Servus Kasperl -  Kasperl & Co.: Die Mausefalle".withoutSeries("Servus Kasperl"))
	}

	@Test
	fun theTitleStaysIfNothingUsefulWouldBeLeft() {
		assertEquals("North and South (1/4)", "North and South (1/4)".withoutSeries("North and South"))
		assertEquals("Tatort", "Tatort".withoutSeries("Tatort"))
		assertEquals("Bloodline", "Bloodline".withoutSeries("Blood"))
		assertEquals("MausSpezial: Marokko-Maus", "MausSpezial: Marokko-Maus".withoutSeries("Die Sendung mit der Maus"))
		assertEquals("Tatort: Borowski", "Tatort: Borowski".withoutSeries(null))
	}
}

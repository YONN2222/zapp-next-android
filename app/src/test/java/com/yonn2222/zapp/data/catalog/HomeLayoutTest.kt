package com.yonn2222.zapp.data.catalog

import com.yonn2222.zapp.data.settings.CONTINUE_WATCHING
import com.yonn2222.zapp.data.settings.EntryOrder
import com.yonn2222.zapp.data.settings.LIVE_NOW
import com.yonn2222.zapp.data.settings.arrangedHome
import com.yonn2222.zapp.data.settings.defaultHomeEntries
import com.yonn2222.zapp.data.settings.isInSeason
import com.yonn2222.zapp.data.settings.limitedRows
import com.yonn2222.zapp.data.settings.moreHomeEntries
import org.joda.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class HomeLayoutTest {

	private val rules = testHomeFilter.rules

	@Test
	fun homeNobodyHasArrangedIsShort() {
		val entries = arrangedHome(EntryOrder(), testRowGroups, rules).visibleKeys(defaultHomeEntries(testRowGroups, rules, emptyList()))

		assertEquals(
			listOf("year_in_review", "continue_watching", "live_now", "for_you", "my_list") +
				listOf("new", "top_series", "top_films", "christmas", "top_docs", "because_watched", "expiring"),
			entries
		)
	}

	@Test
	fun popularIsOffButCanBeSwitchedOn() {
		assertTrue("popular" in moreHomeEntries(testRowGroups, rules))

		val defaults = defaultHomeEntries(testRowGroups, rules, emptyList())
		val switchedOn = arrangedHome(EntryOrder(), testRowGroups, rules).toggle("popular")
		assertTrue("popular" in arrangedHome(switchedOn, testRowGroups, rules).visibleKeys(defaults))
	}

	@Test
	fun christmasStandsFromTheEndOfNovemberToEpiphany() {
		fun isShown(date: String) = isInSeason("christmas", LocalDate.parse(date))

		assertFalse(isShown("2026-11-23"))
		assertTrue(isShown("2026-11-24"))
		assertTrue(isShown("2026-12-31"))
		assertTrue(isShown("2027-01-01"))
		assertTrue(isShown("2027-01-06"))
		assertFalse(isShown("2027-01-07"))
		assertFalse(isShown("2027-06-24"))
		assertTrue(isInSeason("new", LocalDate.parse("2027-06-24")))
	}

	@Test
	fun whoHasArrangedHomeKeepsIt() {
		val stored = EntryOrder(listOf("crime", "live_now"), setOf("new"))

		assertEquals(stored, arrangedHome(stored, testRowGroups, rules))
		val visible = stored.visibleKeys(defaultHomeEntries(testRowGroups, rules, emptyList()))
		assertTrue(visible.indexOf("crime") < visible.indexOf("live_now"))
		assertTrue("comedy" in visible && CURRENT_TOPICS in visible && "new" !in visible)
	}

	@Test
	fun onlyRowsOfTheCatalogGiveWayToTheLimit() {
		val row = JoinedRow("x", "x", emptyList(), parts = emptyList())
		val rows = mapOf("new" to listOf(row), "top_series" to listOf(row), CURRENT_TOPICS to listOf(row, row))
		val entries = listOf(CONTINUE_WATCHING, LIVE_NOW, "new", "top_series", "own_1", CURRENT_TOPICS)

		val limited = limitedRows(entries, rows, setOf(LIVE_NOW, "own_1"), maximum = 4)

		assertEquals(1, limited.getValue("new").size)
		assertEquals(1, limited.getValue("top_series").size)
		assertTrue(limited.getValue(CURRENT_TOPICS).isEmpty())
	}
}

package com.yonn2222.zapp.data.catalog

import com.yonn2222.zapp.ui.components.rowTitles
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class RowGroupsTest {

	@Test
	fun titlesOfAllBroadcastersLeadToOneGroup() {
		assertEquals("crime", group("Crime und spannende Serien"))
		assertEquals("crime", group("Krimi und Thriller "))
		assertEquals("crime", group("Krimi", id = "genre-10028"))
		assertEquals("society", group("Gesellschaft | Themen, die uns bewegen"))
	}

	@Test
	fun rowsAboutOneShowHaveNoGroup() {
		assertNull(group("Westend Girl | Thriller-Drama-Serie"))
		assertNull(group("James Bond 007"))
	}

	@Test
	fun rowsWithoutVideosAreSkipped() {
		assertEquals(
			listOf("Drama"),
			select("Livestreams", "Drama", "Tatort | Trailer", "Newsletter App-Event-Teaser", "")
		)
	}

	@Test
	fun groupsComeFirstAndUnknownRowsAreLimited() {
		assertEquals(listOf("Drama", "Kultur", "A", "B", "C", "D"), select("A", "Drama", "B", "C", "D", "E", "Kultur"))
	}

	@Test
	fun everyGroupHasATitle() {
		assertEquals(defaultRowOrder(testRowGroups).toSet(), rowTitles.keys)
	}

	private fun group(title: String, id: String = "") = testRowGroups.groupOf(title, id)

	private fun select(vararg titles: String) = testRowGroups.select(titles.toList(), { it }, { "" })
}

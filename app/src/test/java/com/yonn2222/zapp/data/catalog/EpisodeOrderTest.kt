package com.yonn2222.zapp.data.catalog

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class EpisodeOrderTest {

	private val source = FakeCatalogSource(Broadcaster.Ard)

	@Test
	fun seasonNumberWinsOverOtherNumbers() {
		assertEquals(1, Season("1922 - Staffel 1", "").number)
		assertEquals(12, Season("Staffel 12", "").number)
		assertEquals(2026, Season("2026", "").number)
		assertEquals(null, Season("Specials", "").number)
	}

	@Test
	fun onlyNumberedSeasonsCount() {
		val titles = listOf("Staffel 1", "1922 - Staffel 1", "2026", "Staffel 2026", "Berlin 1945", "Extras")

		assertEquals(listOf(true, true, false, false, false, false), titles.map { Season(it, "").isNumbered })
	}

	@Test
	fun numberedEpisodesAreAscending() {
		val page = completeSeason("Staffel 1", listOf(episode("special", null), episode("b", 2), episode("a", 1)))

		assertEquals(listOf("a", "b", "special"), page.episodes.map { it.item.id })
		assertFalse(page.isRunningShow)
	}

	@Test
	fun yearsAndListsWithoutNumbersStayNewestFirst() {
		val year = completeSeason("2026", listOf(episode("b", 2), episode("a", 1)))
		val unnumbered = completeSeason("Staffel 1", listOf(episode("b", null), episode("a", null)))

		for (page in listOf(year, unnumbered)) {
			assertEquals(listOf("b", "a"), page.episodes.map { it.item.id })
			assertTrue(page.isRunningShow)
		}
	}

	@Test
	fun longListWithDescendingNumbersIsARunningShow() {
		val dailySoap = listOf(episode("c", 4694), episode("special", null), episode("b", 4693))

		assertTrue(isRunningShow("Sturm der Liebe", dailySoap, isSourceOrder = true))
		assertFalse(isRunningShow("Staffel 1", dailySoap, isSourceOrder = false))
		assertFalse(isRunningShow("Staffel 1", dailySoap.reversed(), isSourceOrder = true))
		assertTrue(isRunningShow("2026", dailySoap.reversed(), isSourceOrder = true))
	}

	private fun episode(id: String, number: Int?) = Episode(source.item(id), number, null)
}

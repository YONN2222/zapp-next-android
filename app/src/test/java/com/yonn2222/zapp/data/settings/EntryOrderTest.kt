package com.yonn2222.zapp.data.settings

import org.junit.Assert.assertEquals
import org.junit.Test

class EntryOrderTest {

	private val defaults = listOf("a", "b", "c", "d")

	@Test
	fun lastVisibleEntryCanNotBeHidden() {
		val order = EntryOrder(hiddenKeys = setOf("a", "b", "c"))

		assertEquals(false, order.canToggle("d", defaults, minVisible = 1))
		assertEquals(true, order.canToggle("a", defaults, minVisible = 1))
		assertEquals(true, order.toggle("a").canToggle("d", defaults, minVisible = 1))
	}

	@Test
	fun entryTakesThePlaceOfAnotherOne() {
		assertEquals(listOf("b", "c", "a", "d"), EntryOrder().move("a", "c", defaults).allKeys(defaults))
		assertEquals(listOf("d", "a", "b", "c"), EntryOrder().move("d", "a", defaults).allKeys(defaults))
	}

	@Test
	fun entryMovesStepByStepAndStaysInsideTheList() {
		val order = EntryOrder().moveBy("b", 1, defaults)

		assertEquals(listOf("a", "c", "b", "d"), order.allKeys(defaults))
		assertEquals(defaults, order.moveBy("b", -1, defaults).allKeys(defaults))
		assertEquals(order, order.moveBy("a", -1, defaults))
		assertEquals(order, order.moveBy("d", 1, defaults))
	}

	@Test
	fun hiddenEntryKeepsItsPlace() {
		val order = EntryOrder().move("d", "a", defaults).toggle("b")

		assertEquals(listOf("d", "a", "b", "c"), order.allKeys(defaults))
		assertEquals(listOf("d", "a", "c"), order.visibleKeys(defaults))
		assertEquals(listOf("d", "a", "b", "c"), order.toggle("b").visibleKeys(defaults))
	}

	@Test
	fun newEntriesAppearAtTheirDefaultPlace() {
		val order = EntryOrder(keys = listOf("d", "b"))

		// "a" is the first one by default, "c" follows "b"
		assertEquals(listOf("a", "d", "b", "c"), order.visibleKeys(defaults))
	}

	@Test
	fun unknownKeysAreIgnored() {
		val order = EntryOrder(keys = listOf("gone", "b", "a", "c", "d"), hiddenKeys = setOf("gone too"))

		assertEquals(listOf("b", "a", "c", "d"), order.visibleKeys(defaults))
	}
}

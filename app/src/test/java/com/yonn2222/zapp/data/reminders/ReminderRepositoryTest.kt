package com.yonn2222.zapp.data.reminders

import com.yonn2222.zapp.data.settings.Setting
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ReminderRepositoryTest {

	private var now = 1_000L
	private val alarms = mutableSetOf<String>()

	private fun repository(vararg stored: Reminder) = ReminderRepository(
		setting = Setting(emptyList(), stored::toList) {},
		scheduleAlarm = { alarms.add(it.id) },
		cancelAlarm = { alarms.remove(it.id) },
		currentMillis = { now }
	)

	@Test
	fun `the same show at another time is another reminder`() {
		val repository = repository()

		repository.toggle(reminder(start = 2_000))
		repository.toggle(reminder(start = 9_000))
		repository.toggle(reminder(start = 2_000))

		assertEquals(listOf(9_000L), repository.reminders.value.map { it.start })
		assertEquals(setOf("zdf 9000"), alarms)
	}

	@Test
	fun `after a restart only shows that are not over get their alarm back`() {
		now = 1_600
		val repository = repository(reminder(start = 500), reminder(start = 2_000))

		repository.restoreAlarms()

		assertEquals(setOf("zdf 2000"), alarms)
		assertEquals(listOf(2_000L), repository.reminders.value.map { it.start })
	}

	@Test
	fun `a late alarm that starts the app still finds its reminder`() {
		now = 2_100
		val repository = repository(reminder(start = 2_000))

		repository.restoreAlarms()

		assertEquals("Terra X", repository.take("zdf 2000")?.title)
		assertNull(repository.take("zdf 2000"))
	}

	@Test
	fun `a reminder appears once and not after the end of the show`() {
		val repository = repository(reminder(start = 2_000), reminder(start = 4_000))

		now = 1_900
		assertEquals("Terra X", repository.take("zdf 2000")?.title)
		assertNull(repository.take("zdf 2000"))

		now = 5_000
		assertNull(repository.take("zdf 4000"))
		assertEquals(emptyList<Reminder>(), repository.reminders.value)
	}

	private fun reminder(start: Long) = Reminder("zdf", "ZDF", "Terra X", start, end = start + 1_000)
}

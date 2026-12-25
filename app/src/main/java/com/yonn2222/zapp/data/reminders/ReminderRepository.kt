package com.yonn2222.zapp.data.reminders

import androidx.annotation.Keep
import com.yonn2222.zapp.data.settings.AppSettings
import com.yonn2222.zapp.data.settings.Setting
import kotlinx.coroutines.flow.StateFlow

/** The user wants to be told before this show starts. Times are in milliseconds. */
@Keep
data class Reminder(
	val channelId: String,
	val channelName: String,
	val title: String,
	val start: Long,
	val end: Long
) {
	val id: String
		get() = reminderId(channelId, start)
}

fun reminderId(channelId: String, start: Long): String = "$channelId $start"

/** The reminders of any profile, also of one that is not active. */
fun remindersOf(profileId: String, settings: AppSettings, alarms: ReminderAlarms) = ReminderRepository(
	setting = settings.of(profileId).reminders,
	scheduleAlarm = { alarms.schedule(it, profileId) },
	cancelAlarm = { alarms.cancel(it, profileId) }
)

/** Keeps the reminders and their alarms together. */
class ReminderRepository(
	private val setting: Setting<List<Reminder>>,
	private val scheduleAlarm: (Reminder) -> Unit,
	private val cancelAlarm: (Reminder) -> Unit,
	private val currentMillis: () -> Long = System::currentTimeMillis
) {

	val reminders: StateFlow<List<Reminder>> = setting.value

	/** Adds the reminder or removes it if it is already there. */
	fun toggle(reminder: Reminder) {
		if (reminders.value.any { it.id == reminder.id }) {
			remove(reminder)
			cancelAlarm(reminder)
		} else {
			setting.set(reminders.value + reminder)
			scheduleAlarm(reminder)
		}
	}

	/** Removes the reminder whose alarm has gone off. @return null if it is not needed any more */
	fun take(id: String): Reminder? {
		val reminder = reminders.value.find { it.id == id } ?: return null
		remove(reminder)

		// the system can hold back an alarm for a long time
		return reminder.takeIf { currentMillis() < it.end }
	}

	/**
	 * Alarms get lost when the device restarts. Call this when the app starts, which also happens then. A
	 * late alarm can be what starts the app, so shows that are already on keep their reminder.
	 */
	fun restoreAlarms() {
		val (neededOnes, missedOnes) = reminders.value.partition { currentMillis() < it.end }

		if (missedOnes.isNotEmpty()) {
			setting.set(neededOnes)
		}
		neededOnes.forEach(scheduleAlarm)
	}

	private fun remove(reminder: Reminder) = setting.set(reminders.value.filter { it.id != reminder.id })
}

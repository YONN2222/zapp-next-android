package com.yonn2222.zapp.data.reminders

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import android.text.format.DateFormat
import androidx.core.app.NotificationCompat
import androidx.core.content.getSystemService
import com.yonn2222.zapp.R
import com.yonn2222.zapp.data.profiles.ActiveProfile
import com.yonn2222.zapp.data.settings.AppSettings
import com.yonn2222.zapp.ui.main.MainActivity
import com.yonn2222.zapp.util.NotificationHelper
import java.util.Date
import kotlin.time.Duration.Companion.minutes
import org.koin.core.component.KoinComponent
import org.koin.core.component.inject

private const val EXTRA_REMINDER_ID = "reminder_id"
private const val EXTRA_PROFILE_ID = "profile_id"

/** The first one has no name, as in older versions, so their alarms are replaced and not doubled. */
private val ACTION_ALARM: String? = null
private const val ACTION_SLEEPING = "sleeping"
private const val NOTIFICATION_TAG = "reminder"
private val TIME_BEFORE_START = 5.minutes

/** Shorter ones are not possible on current Android versions. */
private val WINDOW = 10.minutes

/** Wakes the app shortly before a show starts. */
class ReminderAlarms(private val context: Context) {

	private val alarmManager = context.getSystemService<AlarmManager>()!!

	/** @param profileId who wants to be reminded, somebody else can use the app then */
	fun schedule(reminder: Reminder, profileId: String) {
		val time = reminder.start - TIME_BEFORE_START.inWholeMilliseconds
		val intent = alarmIntent(reminder, profileId, ACTION_ALARM)

		if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S || alarmManager.canScheduleExactAlarms()) {
			alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, time, intent)
		} else {
			// goes off somewhere in the window, so this ends when the show starts
			val windowMillis = WINDOW.inWholeMilliseconds
			val windowStart = reminder.start - windowMillis
			alarmManager.setWindow(AlarmManager.RTC_WAKEUP, windowStart, windowMillis, intent)
			// a sleeping device holds back the first one, the second one to go off finds no reminder any more
			alarmManager.setAndAllowWhileIdle(
				AlarmManager.RTC_WAKEUP, windowStart, alarmIntent(reminder, profileId, ACTION_SLEEPING)
			)
		}
	}

	fun cancel(reminder: Reminder, profileId: String) {
		alarmManager.cancel(alarmIntent(reminder, profileId, ACTION_ALARM))
		alarmManager.cancel(alarmIntent(reminder, profileId, ACTION_SLEEPING))
	}

	private fun alarmIntent(reminder: Reminder, profileId: String, action: String?): PendingIntent = PendingIntent.getBroadcast(
		context,
		// with the same number a new alarm would replace the others
		(profileId + reminder.id).hashCode(),
		Intent(context, ReminderReceiver::class.java)
			.setAction(action)
			.putExtra(EXTRA_REMINDER_ID, reminder.id)
			.putExtra(EXTRA_PROFILE_ID, profileId),
		PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
	)
}

/** Shows the notification. Is also called when the device has restarted, but starting the app is enough then. */
class ReminderReceiver : BroadcastReceiver(), KoinComponent {

	private val settings: AppSettings by inject()
	private val alarms: ReminderAlarms by inject()
	private val activeProfile: ActiveProfile by inject()

	override fun onReceive(context: Context, intent: Intent) {
		val id = intent.getStringExtra(EXTRA_REMINDER_ID) ?: return
		val profileId = intent.getStringExtra(EXTRA_PROFILE_ID) ?: return
		remindersOf(profileId, settings, alarms).take(id)?.let { showNotification(context, it, profileId) }
	}

	private fun showNotification(context: Context, reminder: Reminder, profileId: String) {
		val notificationId = (profileId + reminder.id).hashCode()
		val time = DateFormat.getTimeFormat(context).format(Date(reminder.start))
		val openChannel = PendingIntent.getActivity(
			context,
			notificationId,
			MainActivity.getChannelIntent(context, profileId, reminder.channelId),
			PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
		)
		val notification = NotificationCompat.Builder(context, NotificationHelper.CHANNEL_ID_REMINDERS)
			.setSmallIcon(R.drawable.ic_zapp_tv)
			.setContentTitle(reminder.title)
			.setContentText(context.getString(R.string.reminder_text, time, reminder.channelName))
			.setSubText(activeProfile.nameToShow(profileId))
			.setPriority(NotificationCompat.PRIORITY_HIGH)
			.setCategory(NotificationCompat.CATEGORY_REMINDER)
			.setAutoCancel(true)
			.setContentIntent(openChannel)
			.build()

		NotificationHelper.createReminderChannel(context)
		NotificationHelper.show(context, NOTIFICATION_TAG, notificationId, notification)
	}
}

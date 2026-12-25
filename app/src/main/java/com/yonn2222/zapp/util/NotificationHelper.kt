package com.yonn2222.zapp.util

import android.Manifest
import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.ActivityCompat
import androidx.core.app.NotificationManagerCompat
import com.yonn2222.zapp.R
import timber.log.Timber

object NotificationHelper {

	const val BACKGROUND_PLAYBACK_NOTIFICATION_ID = 23

	const val CHANNEL_ID_BACKGROUND_PLAYBACK = "background_playback"
	const val CHANNEL_ID_DOWNLOAD_PROGRESS = "download_progress"
	const val CHANNEL_ID_DOWNLOAD_EVENT = "download_event"
	const val CHANNEL_ID_REMINDERS = "reminders"
	const val CHANNEL_ID_NEW_EPISODES = "new_episodes"
	const val CHANNEL_ID_EXPIRING = "expiring"

	fun hasNotificationPermissionGranted(context: Context): Boolean {
		if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
			return true
		}

		return ActivityCompat.checkSelfPermission(
			context,
			Manifest.permission.POST_NOTIFICATIONS
		) == PackageManager.PERMISSION_GRANTED
	}

	@JvmStatic
	fun createBackgroundPlaybackChannel(context: Context) {
		createNotificationChannel(
			context, CHANNEL_ID_BACKGROUND_PLAYBACK,
			R.string.notification_channel_name_background_playback, NotificationManagerCompat.IMPORTANCE_LOW
		)
	}

	fun createDownloadProgressChannel(context: Context) {
		createNotificationChannel(
			context, CHANNEL_ID_DOWNLOAD_PROGRESS,
			R.string.notification_channel_name_download_progress, NotificationManagerCompat.IMPORTANCE_LOW
		)
	}

	fun createDownloadEventChannel(context: Context) {
		createNotificationChannel(
			context, CHANNEL_ID_DOWNLOAD_EVENT,
			R.string.notification_channel_name_download_event, NotificationManagerCompat.IMPORTANCE_DEFAULT
		)
	}

	/** Appears above other apps, because the show starts soon. */
	fun createReminderChannel(context: Context) {
		createNotificationChannel(
			context, CHANNEL_ID_REMINDERS,
			R.string.notification_channel_name_reminders, NotificationManagerCompat.IMPORTANCE_HIGH
		)
	}

	fun createNewEpisodesChannel(context: Context) {
		createNotificationChannel(
			context, CHANNEL_ID_NEW_EPISODES,
			R.string.notification_channel_name_new_episodes, NotificationManagerCompat.IMPORTANCE_DEFAULT
		)
	}

	fun createExpiringChannel(context: Context) {
		createNotificationChannel(
			context, CHANNEL_ID_EXPIRING,
			R.string.row_expiring, NotificationManagerCompat.IMPORTANCE_DEFAULT
		)
	}

	/** Does nothing if the user does not allow notifications. */
	@SuppressLint("MissingPermission")
	fun show(context: Context, tag: String, id: Int, notification: Notification) {
		if (hasNotificationPermissionGranted(context)) {
			NotificationManagerCompat.from(context).notify(tag, id, notification)
		}
	}

	private fun createNotificationChannel(
		context: Context,
		channelId: String,
		nameResId: Int,
		importance: Int
	) {
		if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) {
			return
		}

		val name: CharSequence = context.getString(nameResId)
		val channel = NotificationChannel(channelId, name, importance)

		// Register the channel with the system; you can't change the importance
		// or other notification behaviors after this
		val notificationManager = context.getSystemService(NotificationManager::class.java)

		if (notificationManager == null) {
			Timber.w("NotificationManager not found")
		} else {
			notificationManager.createNotificationChannel(channel)
		}
	}
}

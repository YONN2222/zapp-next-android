package com.yonn2222.zapp.download

import android.app.Notification
import android.app.PendingIntent
import android.content.Context
import android.text.format.Formatter
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.yonn2222.zapp.R
import com.yonn2222.zapp.data.library.DownloadStatus
import com.yonn2222.zapp.data.profiles.ActiveProfile
import com.yonn2222.zapp.ui.main.MainActivity
import com.yonn2222.zapp.util.NotificationHelper

/** At most one message per video, and the progress of the running worker. */
class DownloadNotifications(
	private val context: Context,
	private val activeProfile: ActiveProfile,

	/** Finds the profile that has loaded a show. */
	private val findOwner: suspend (showId: Int) -> String
) {

	private companion object {
		const val MESSAGE_TAG = "download"
	}

	private val manager = NotificationManagerCompat.from(context)

	fun createChannels() {
		NotificationHelper.createDownloadProgressChannel(context)
		NotificationHelper.createDownloadEventChannel(context)
	}

	suspend fun progress(
		showId: Int,
		title: String,
		percent: Int,
		loadedBytes: Long,
		totalBytes: Long,
		cancelIntent: PendingIntent
	): Notification {
		val builder = builder(NotificationHelper.CHANNEL_ID_DOWNLOAD_PROGRESS, title, showId)
			.setSmallIcon(android.R.drawable.stat_sys_download)
			.setContentText(context.getString(R.string.notification_download_downloading))
			.setPriority(NotificationCompat.PRIORITY_MIN)
			.setOngoing(true)
			.setSilent(true)
			.setProgress(100, percent, percent == 0)
			.addAction(R.drawable.lucide_x, context.getString(R.string.cancel), cancelIntent)

		if (totalBytes > 0) {
			val loaded = Formatter.formatShortFileSize(context, loadedBytes)
			val total = Formatter.formatShortFileSize(context, totalBytes)
			builder.setSubText(
				context.getString(R.string.notification_download_downloading_size, loaded, total)
			)
		}

		return builder.build()
	}

	suspend fun showWaiting(showId: Int, title: String, status: DownloadStatus) {
		val text = when (status) {
			DownloadStatus.WAITING_FOR_WIFI -> R.string.download_waiting_wifi
			DownloadStatus.WAITING_FOR_INTERNET -> R.string.download_waiting_internet
			DownloadStatus.WAITING_FOR_SPACE -> R.string.download_waiting_space
			else -> R.string.notification_download_downloading
		}

		show(
			showId,
			builder(NotificationHelper.CHANNEL_ID_DOWNLOAD_PROGRESS, title, showId)
				.setSmallIcon(android.R.drawable.stat_sys_download)
				.setContentText(context.getString(text))
				.setPriority(NotificationCompat.PRIORITY_MIN)
				.setSilent(true)
		)
	}

	suspend fun showCompleted(showId: Int, title: String) {
		show(
			showId,
			builder(NotificationHelper.CHANNEL_ID_DOWNLOAD_EVENT, title, showId)
				.setSmallIcon(R.drawable.lucide_check)
				.setContentText(context.getString(R.string.notification_download_complete))
		)
	}

	suspend fun showFailed(showId: Int, title: String, error: DownloadError) {
		val note = context.getString(R.string.download_failed)

		show(
			showId,
			builder(NotificationHelper.CHANNEL_ID_DOWNLOAD_EVENT, title, showId, note)
				.setSmallIcon(R.drawable.lucide_x)
				.setContentText(context.getString(error.text))
				.addAction(
					R.drawable.lucide_rotate_cw,
					context.getString(R.string.try_again),
					RetryDownloadBroadcastReceiver.getPendingIntent(context, showId)
				)
		)
	}

	fun cancel(showId: Int) {
		manager.cancel(MESSAGE_TAG, showId)
	}

	private fun show(showId: Int, builder: NotificationCompat.Builder) {
		NotificationHelper.show(context, MESSAGE_TAG, showId, builder.build())
	}

	private suspend fun builder(
		channelId: String,
		title: String,
		showId: Int,
		note: String? = null
	): NotificationCompat.Builder {
		val ownerId = findOwner(showId)
		val openMyList = PendingIntent.getActivity(
			context,
			// others open something else of the same profile
			(MESSAGE_TAG + ownerId).hashCode(),
			MainActivity.getMyListIntent(context, ownerId),
			PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
		)

		return NotificationCompat.Builder(context, channelId)
			.setContentTitle(title)
			.setSubText(listOfNotNull(note, activeProfile.nameToShow(ownerId)).joinToString().ifEmpty { null })
			.setOnlyAlertOnce(true)
			.setAutoCancel(true)
			.setCategory(NotificationCompat.CATEGORY_PROGRESS)
			.setContentIntent(openMyList)
	}
}

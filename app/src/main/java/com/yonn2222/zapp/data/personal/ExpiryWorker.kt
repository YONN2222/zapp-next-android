package com.yonn2222.zapp.data.personal

import android.app.PendingIntent
import android.content.Context
import androidx.core.app.NotificationCompat
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.yonn2222.zapp.R
import com.yonn2222.zapp.data.catalog.CatalogItem
import com.yonn2222.zapp.data.library.ZappDatabase
import com.yonn2222.zapp.data.profiles.ActiveProfile
import com.yonn2222.zapp.data.settings.AppSettings
import com.yonn2222.zapp.ui.main.MainActivity
import com.yonn2222.zapp.util.NotificationHelper
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.flow.first
import org.joda.time.DateTime
import org.koin.core.component.KoinComponent
import org.koin.core.component.inject

private const val WORK = "expiring"
private const val NOTIFICATION_TAG = "expiring"

/** @param day on which the user was told, so it happens only once a day */
data class ExpiryNotice(val day: String = "", val items: List<CatalogItem> = emptyList())

/** What [videosWithEnd] finds, for every profile that has something. */
suspend fun videosWithEndByProfile(database: ZappDatabase, now: DateTime): Map<String, List<CatalogItem>> {
	return database.savedTitleDao().getProfileIds().associateWith { profileId ->
		val saved = database.savedTitleDao().getAll(profileId).first().mapNotNull { it.item } +
			database.collectionDao().getShows(profileId).first().mapNotNull { it.item }

		videosWithEnd(saved, database.mediathekShowDao().getStartedShows(profileId).first(), now)
	}
}

/** Tells every profile in the evening what ends tomorrow, then waits for the next such evening. */
class ExpiryWorker(
	private val context: Context,
	parameters: WorkerParameters
) : CoroutineWorker(context, parameters), KoinComponent {

	companion object {

		/** Call this whenever the list of the user changes. */
		fun schedule(context: Context) {
			val work = OneTimeWorkRequestBuilder<ExpiryWorker>().build()
			WorkManager.getInstance(context).enqueueUniqueWork(WORK, ExistingWorkPolicy.REPLACE, work)
		}
	}

	private val database: ZappDatabase by inject()
	private val settings: AppSettings by inject()
	private val activeProfile: ActiveProfile by inject()

	override suspend fun doWork(): Result {
		val now = DateTime.now()
		val today = now.toLocalDate().toString()
		val videosByProfile = videosWithEndByProfile(database, now)

		videosByProfile.forEach { (profileId, videos) ->
			val notices = settings.expiryNotices.value.value
			val ending = videosToNotify(videos, now)

			if (ending.isNotEmpty() && notices[profileId]?.day != today) {
				settings.expiryNotices.set(notices + (profileId to ExpiryNotice(today, ending)))
				showNotification(profileId, ending)
			}
		}

		nextExpiryNotification(videosByProfile.values.flatten(), now)?.let { time ->
			val work = OneTimeWorkRequestBuilder<ExpiryWorker>()
				.setInitialDelay(time.millis - now.millis, TimeUnit.MILLISECONDS)
				.build()
			// replacing would cancel this run
			WorkManager.getInstance(context).enqueueUniqueWork(WORK, ExistingWorkPolicy.APPEND_OR_REPLACE, work)
		}

		return Result.success()
	}

	private fun showNotification(profileId: String, videos: List<CatalogItem>) {
		val id = (NOTIFICATION_TAG + profileId).hashCode()
		val intent = videos.singleOrNull()
			?.let { MainActivity.getExpiringIntent(context, profileId, it.libraryId) }
			?: MainActivity.getMyListIntent(context, profileId)
		val open = PendingIntent.getActivity(
			context, id, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
		)
		val text = context.getString(R.string.expires_tomorrow, videos.joinToString { nameOf(it) })
		val notification = NotificationCompat.Builder(context, NotificationHelper.CHANNEL_ID_EXPIRING)
			.setSmallIcon(R.drawable.ic_zapp_tv)
			.setContentTitle(context.getString(R.string.row_expiring))
			.setContentText(text)
			.setSubText(activeProfile.nameToShow(profileId))
			.setStyle(NotificationCompat.BigTextStyle().bigText(text))
			.setAutoCancel(true)
			.setContentIntent(open)
			.build()

		NotificationHelper.createExpiringChannel(context)
		NotificationHelper.show(context, NOTIFICATION_TAG, id, notification)
	}

	/** An episode alone would only be "Folge 3". */
	private fun nameOf(item: CatalogItem): String {
		val series = item.subtitle.takeIf { item.seriesId != null && !it.isNullOrEmpty() && it != item.title }
		return if (series == null) item.title else "$series: ${item.title}"
	}
}

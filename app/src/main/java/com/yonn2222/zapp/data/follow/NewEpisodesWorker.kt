package com.yonn2222.zapp.data.follow

import android.app.PendingIntent
import android.content.Context
import androidx.core.app.NotificationCompat
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.yonn2222.zapp.R
import com.yonn2222.zapp.data.catalog.CatalogItem
import com.yonn2222.zapp.data.catalog.Episode
import com.yonn2222.zapp.data.catalog.withoutSeries
import com.yonn2222.zapp.data.profiles.ActiveProfile
import com.yonn2222.zapp.data.settings.AppSettings
import com.yonn2222.zapp.ui.main.MainActivity
import com.yonn2222.zapp.util.NotificationHelper
import java.util.concurrent.TimeUnit
import kotlin.time.Duration
import kotlinx.coroutines.CancellationException
import org.joda.time.LocalTime
import org.koin.core.component.KoinComponent
import org.koin.core.component.get
import org.koin.core.component.inject
import org.koin.core.parameter.parametersOf
import org.koin.core.qualifier.named
import timber.log.Timber

private const val HOURS_BETWEEN_CHECKS = 4L
private const val NOTIFICATION_TAG = "new_episodes"
private const val NIGHT_START = 22
private const val NIGHT_END = 8

/** Name of the [FollowRepository] of any profile, its parameter is the id. */
const val OF_PROFILE = "of_profile"

fun isNight(time: LocalTime): Boolean = time.hourOfDay >= NIGHT_START || time.hourOfDay < NIGHT_END

/** Looks for new episodes a few times a day and tells the user about them, but never at night. */
class NewEpisodesWorker(
	private val context: Context,
	parameters: WorkerParameters
) : CoroutineWorker(context, parameters), KoinComponent {

	companion object {

		private const val REGULAR_WORK = "new_episodes"
		private const val SINGLE_WORK = "new_episodes_now"

		private val constraints = Constraints(requiredNetworkType = NetworkType.CONNECTED)

		/**
		 * Looks for new episodes once and then regularly, until the user follows no series any more.
		 *
		 * @param delay before the first time, which also learns the episodes a series already has
		 */
		fun start(context: Context, delay: Duration) {
			val workManager = WorkManager.getInstance(context)
			val regularWork = PeriodicWorkRequestBuilder<NewEpisodesWorker>(HOURS_BETWEEN_CHECKS, TimeUnit.HOURS)
				.setInitialDelay(HOURS_BETWEEN_CHECKS, TimeUnit.HOURS)
				.setConstraints(constraints)
				.build()
			val singleWork = OneTimeWorkRequestBuilder<NewEpisodesWorker>()
				.setInitialDelay(delay.inWholeSeconds, TimeUnit.SECONDS)
				.setConstraints(constraints)
				.build()

			workManager.enqueueUniquePeriodicWork(REGULAR_WORK, ExistingPeriodicWorkPolicy.KEEP, regularWork)
			workManager.enqueueUniqueWork(SINGLE_WORK, ExistingWorkPolicy.REPLACE, singleWork)
		}
	}

	private val activeProfile: ActiveProfile by inject()
	private val settings: AppSettings by inject()

	override suspend fun doWork(): Result {
		settings.episodesCheckedAt.set(System.currentTimeMillis())
		val repositories = activeProfile.profiles.value.associate { profile ->
			profile.id to get<FollowRepository>(named(OF_PROFILE)) { parametersOf(profile.id) }
		}

		if (repositories.values.all { it.series.value.isEmpty() }) {
			WorkManager.getInstance(context).cancelUniqueWork(REGULAR_WORK)
		}

		// nothing of the catalog is asked for in the classic mode
		repositories.filterKeys { !settings.of(it).isClassic }
			.forEach { (profileId, repository) -> lookForEpisodes(repository, profileId) }

		return Result.success()
	}

	private suspend fun lookForEpisodes(repository: FollowRepository, profileId: String) {
		for (followed in repository.series.value) {
			// at night they stay unknown, so the user is told in the morning
			if (followed.knownEpisodeIds != null && isNight(LocalTime.now())) {
				continue
			}

			try {
				val episodes = repository.findNewEpisodes(followed)
				if (episodes.isNotEmpty()) showNotification(followed.item, episodes, profileId)
			} catch (e: CancellationException) {
				throw e
			} catch (e: Exception) {
				// one series must not stop the others
				Timber.w(e, "could not look for new episodes")
			}
		}
	}

	/** One per series, a later one replaces it. */
	private fun showNotification(series: CatalogItem, episodes: List<Episode>, profileId: String) {
		val id = (profileId + series.libraryId).hashCode()
		val openSeries = PendingIntent.getActivity(
			context,
			id,
			MainActivity.getSeriesIntent(context, profileId, series.libraryId),
			PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
		)
		val text = if (episodes.size == 1) {
			context.getString(R.string.new_episode, episodes.first().item.title.withoutSeries(series.title))
		} else {
			context.resources.getQuantityString(R.plurals.new_episodes, episodes.size, episodes.size)
		}
		val notification = NotificationCompat.Builder(context, NotificationHelper.CHANNEL_ID_NEW_EPISODES)
			.setSmallIcon(R.drawable.ic_zapp_tv)
			.setContentTitle(series.title)
			.setContentText(text)
			.setSubText(activeProfile.nameToShow(profileId))
			.setAutoCancel(true)
			.setContentIntent(openSeries)
			.build()

		NotificationHelper.createNewEpisodesChannel(context)
		NotificationHelper.show(context, NOTIFICATION_TAG, id, notification)
	}
}

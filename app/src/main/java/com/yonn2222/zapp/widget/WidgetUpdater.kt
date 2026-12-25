package com.yonn2222.zapp.widget

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.widget.RemoteViews
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import com.yonn2222.zapp.data.library.MediathekRepository
import com.yonn2222.zapp.data.live.ChannelRepository
import com.yonn2222.zapp.data.live.program.ProgramRepository
import com.yonn2222.zapp.data.settings.AppSettings
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.joda.time.DateTime
import timber.log.Timber

private const val WORK = "widgets"

/** Narrower widgets only have room for one video or channel. */
private const val WIDE_FROM_DP = 220

/** Puts what the app has stored into the widgets on the home screen. Never loads the programme. */
class WidgetUpdater(
	private val context: Context,
	private val mediathekRepository: MediathekRepository,
	private val channelRepository: ChannelRepository,
	private val programRepository: ProgramRepository,
	private val settings: AppSettings,
	private val currentTime: () -> DateTime = DateTime::now
) {

	// an update that started earlier must not overwrite a newer one
	private val mutex = Mutex()

	/** What the widgets show of started videos. */
	private var shownIds: List<String>? = null

	/** @param policy [ExistingWorkPolicy.APPEND_OR_REPLACE] from the work itself, replacing would cancel it */
	suspend fun update(policy: ExistingWorkPolicy = ExistingWorkPolicy.REPLACE) = mutex.withLock {
		withContext(Dispatchers.IO) {
			try {
				updateStarted()
				updateLive(policy)
			} catch (e: CancellationException) {
				throw e
			} catch (e: Exception) {
				// a widget is not worth a crash of the app
				Timber.w(e, "could not update the widgets")
			}
		}
	}

	private suspend fun updateStarted() {
		val ids = idsOf(ContinueWidget::class.java)
		if (ids.isEmpty()) {
			return
		}

		val tiles = startedTiles(mediathekRepository.getShowsToContinue().first())
		if (tiles.map { it.id } != shownIds) {
			// covers take a while, and until then nothing of another profile may stay
			showStarted(ids, tiles.map { TileWithCover(it, cover = null) })
			shownIds = tiles.map { it.id }
		}
		showStarted(ids, tiles.map { TileWithCover(it, loadCover(context, it.imageUrl)) })
	}

	private fun showStarted(ids: IntArray, tiles: List<TileWithCover>) {
		ids.forEach { show(it) { isWide -> startedViews(context, tiles, isWide) } }
	}

	private suspend fun updateLive(policy: ExistingWorkPolicy) {
		val ids = idsOf(LiveWidget::class.java)
		if (ids.isEmpty()) {
			return
		}

		val channels = widgetChannels(channelRepository.getChannelList().list, settings.liveRegions.value.value)
		val shows = programRepository.getStoredShows(channels.map { it.id })
		val now = currentTime()
		val lines = channelLines(channels, shows, now)

		ids.forEach { show(it) { isWide -> liveViews(context, lines, isWide) } }

		nextChange(channels, shows, now)?.let { plan(it.millis - now.millis, policy) }
	}

	/** Without WorkManager, as in tests, the widgets only change with the app. */
	private fun plan(delayMillis: Long, policy: ExistingWorkPolicy) {
		if (!WorkManager.isInitialized()) {
			return
		}
		val work = OneTimeWorkRequestBuilder<WidgetWorker>()
			.setInitialDelay(delayMillis, TimeUnit.MILLISECONDS)
			.build()
		WorkManager.getInstance(context).enqueueUniqueWork(WORK, policy, work)
	}

	private fun idsOf(widget: Class<*>): IntArray {
		// devices without a home screen for widgets have no manager
		val manager: AppWidgetManager? = AppWidgetManager.getInstance(context)
		return manager?.getAppWidgetIds(ComponentName(context, widget)) ?: IntArray(0)
	}

	private fun show(id: Int, views: (isWide: Boolean) -> RemoteViews) {
		val manager = AppWidgetManager.getInstance(context)
		val width = manager.getAppWidgetOptions(id).getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH)
		manager.updateAppWidget(id, views(width >= WIDE_FROM_DP))
	}
}

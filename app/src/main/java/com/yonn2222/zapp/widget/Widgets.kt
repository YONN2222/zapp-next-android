package com.yonn2222.zapp.widget

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.os.Bundle
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.WorkerParameters
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import org.koin.core.component.KoinComponent
import org.koin.core.component.inject

/** The system asks for new content after adding, resizing and restarting. */
abstract class ZappWidget : AppWidgetProvider(), KoinComponent {

	private val updater: WidgetUpdater by inject()
	private val scope: CoroutineScope by inject()

	override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) = update()

	override fun onAppWidgetOptionsChanged(
		context: Context,
		appWidgetManager: AppWidgetManager,
		appWidgetId: Int,
		newOptions: Bundle
	) = update()

	/** Not with WorkManager: finishing work can make the system ask again, without an end. */
	private fun update() {
		// null if the method is called directly, as in tests
		val pending = goAsync()
		scope.launch {
			try {
				updater.update()
			} finally {
				pending?.finish()
			}
		}
	}
}

/** "Weiterschauen" */
class ContinueWidget : ZappWidget()

/** "Jetzt live" */
class LiveWidget : ZappWidget()

/** Runs when a show of the live widget has ended. */
class WidgetWorker(context: Context, parameters: WorkerParameters) : CoroutineWorker(context, parameters), KoinComponent {

	private val updater: WidgetUpdater by inject()

	override suspend fun doWork(): Result {
		updater.update(ExistingWorkPolicy.APPEND_OR_REPLACE)
		return Result.success()
	}
}

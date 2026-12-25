package com.yonn2222.zapp.download

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.yonn2222.zapp.data.catalog.AgeBlockedException
import com.yonn2222.zapp.data.catalog.GeoBlockedException
import com.yonn2222.zapp.data.library.MediathekRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import org.koin.core.component.KoinComponent
import org.koin.core.component.inject
import timber.log.Timber

/** Button in the notification of a failed download. */
class RetryDownloadBroadcastReceiver : BroadcastReceiver(), KoinComponent {

	companion object {

		private const val EXTRA_PERSISTED_SHOW_ID = "EXTRA_PERSISTED_SHOW_ID"

		fun getPendingIntent(context: Context, persistedShowId: Int): PendingIntent {
			val intent = Intent(context, RetryDownloadBroadcastReceiver::class.java)
				.putExtra(EXTRA_PERSISTED_SHOW_ID, persistedShowId)

			return PendingIntent.getBroadcast(
				context,
				// with the same number all buttons would start the same video
				persistedShowId,
				intent,
				PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
			)
		}
	}

	private val downloadController: DownloadController by inject()
	private val library: MediathekRepository by inject()
	private val notifications: DownloadNotifications by inject()
	private val scope: CoroutineScope by inject()

	override fun onReceive(context: Context, intent: Intent) {
		val persistedShowId = intent.getIntExtra(EXTRA_PERSISTED_SHOW_ID, 0)
		val pendingResult = goAsync()

		scope.launch {
			try {
				downloadController.resume(persistedShowId)
			} catch (e: Exception) {
				Timber.w(e)
				showFailed(persistedShowId, e)
			} finally {
				pendingResult.finish()
			}
		}
	}

	private suspend fun showFailed(showId: Int, exception: Exception) {
		val error = when (exception) {
			is DownloadFailedException -> exception.error
			is GeoBlockedException, is AgeBlockedException -> DownloadError.Blocked
			else -> DownloadError.Connection
		}
		notifications.showFailed(showId, library.getPersistedShow(showId).first().mediathekShow.title, error)
	}
}

package com.yonn2222.zapp.player

import android.app.Notification
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.ServiceConnection
import android.graphics.Color
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.getSystemService
import androidx.lifecycle.LifecycleService
import androidx.lifecycle.lifecycleScope
import androidx.media3.ui.DefaultMediaDescriptionAdapter
import androidx.media3.ui.PlayerNotificationManager
import androidx.media3.ui.PlayerNotificationManager.MediaDescriptionAdapter
import com.yonn2222.zapp.R
import com.yonn2222.zapp.data.profiles.ActiveProfile
import com.yonn2222.zapp.util.NotificationHelper
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.launch
import org.koin.android.ext.android.inject

private const val ACTION_START_IN_BACKGROUND = "com.yonn2222.zapp.action.START_IN_BACKGROUND"

/**
 * Owns the player. Lives as long as the player is visible or plays in the background with a
 * notification.
 */
class BackgroundPlayerService : LifecycleService(), PlayerNotificationManager.NotificationListener {

	companion object {

		/** @param connection gets a [Binder] */
		fun bind(context: Context, connection: ServiceConnection) {
			context.bindService(Intent(context, BackgroundPlayerService::class.java), connection, Context.BIND_AUTO_CREATE)
		}
	}

	private val player: Player by inject()
	private val activeProfile: ActiveProfile by inject()
	private var notificationManager: PlayerNotificationManager? = null

	private val leaveListener = {
		stopPlaybackInBackground()
		player.close()
		// an error can still name the video
		NotificationManagerCompat.from(this).cancel(NotificationHelper.BACKGROUND_PLAYBACK_NOTIFICATION_ID)
	}

	override fun onCreate() {
		super.onCreate()
		activeProfile.addLeaveListener(leaveListener)

		lifecycleScope.launch {
			player.output.collect { notificationManager?.setPlayer(it) }
		}
		lifecycleScope.launch {
			player.error.filterNotNull().collect(::onPlayerError)
		}
		lifecycleScope.launch {
			// this can only be answered on the screen
			player.asksForMobileData.collect { if (it) onPlayerError(PlayerError(R.string.mobile_data_title)) }
		}
	}

	override fun onBind(intent: Intent): IBinder {
		super.onBind(intent)
		return Binder()
	}

	override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
		super.onStartCommand(intent, flags, startId)

		if (intent?.action == ACTION_START_IN_BACKGROUND) {
			showPlayerNotification()
		}
		return START_NOT_STICKY
	}

	override fun onTaskRemoved(rootIntent: Intent?) {
		super.onTaskRemoved(rootIntent)
		stopPlaybackInBackground()
	}

	override fun onDestroy() {
		activeProfile.removeLeaveListener(leaveListener)
		stopPlaybackInBackground()
		player.destroy()
		super.onDestroy()
	}

	/** Moves this service to the foreground, so the system does not destroy it. */
	private fun showPlayerNotification() {
		if (notificationManager != null) {
			return
		}

		notificationManager = PlayerNotificationManager
			.Builder(
				this,
				NotificationHelper.BACKGROUND_PLAYBACK_NOTIFICATION_ID,
				NotificationHelper.CHANNEL_ID_BACKGROUND_PLAYBACK,
			)
			.setMediaDescriptionAdapter(NotificationTexts())
			.setNotificationListener(this)
			.build()
			.apply {
				setUsePlayPauseActions(true)
				setUseFastForwardAction(true)
				setUseFastForwardActionInCompactView(true)
				setUseRewindAction(true)
				setUseRewindActionInCompactView(true)
				setSmallIcon(R.drawable.ic_zapp_tv)
				setColor(Color.BLACK)
				setColorized(true)
				setPlayer(player.output.value)
				setMediaSessionToken(player.mediaSession.platformToken)
			}
	}

	private fun stopPlaybackInBackground() {
		ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
		stopSelf()

		val manager = notificationManager
		notificationManager = null
		// also calls onNotificationCancelled
		manager?.setPlayer(null)
	}

	private fun onPlayerError(error: PlayerError) {
		if (notificationManager == null) {
			return
		}

		stopPlaybackInBackground()

		val message = getString(error.text, error.name)
		val notification = NotificationCompat.Builder(this, NotificationHelper.CHANNEL_ID_BACKGROUND_PLAYBACK)
			.setContentTitle(player.currentVideo.value?.heading)
			.setContentText(message)
			.setColor(Color.BLACK)
			.setSmallIcon(R.drawable.ic_zapp_tv)
			.setStyle(NotificationCompat.BigTextStyle().bigText(message))
			.setOnlyAlertOnce(true)
			.setAutoCancel(true)
			.setContentIntent(createOpenPlayerIntent())
			.build()

		getSystemService<android.app.NotificationManager>()
			?.notify(NotificationHelper.BACKGROUND_PLAYBACK_NOTIFICATION_ID, notification)
	}

	override fun onNotificationPosted(notificationId: Int, notification: Notification, ongoing: Boolean) {
		// a paused television needs the app too
		if (ongoing || player.isCasting) {
			startForeground(notificationId, notification)
		} else {
			// can be swiped away while the video is paused
			ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_DETACH)
		}
	}

	override fun onNotificationCancelled(notificationId: Int, dismissedByUser: Boolean) = stopPlaybackInBackground()

	private fun createOpenPlayerIntent(): PendingIntent {
		return PendingIntent.getActivity(
			this,
			0,
			PlayerActivity.getStartIntent(this, player.currentVideo.value!!, activeProfile.id.value),
			PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
		)
	}

	/** Opens the video that is playing now, which can be another one than at the start. */
	private inner class NotificationTexts : MediaDescriptionAdapter by DefaultMediaDescriptionAdapter(null) {
		override fun createCurrentContentIntent(player: androidx.media3.common.Player) = createOpenPlayerIntent()
	}

	inner class Binder : android.os.Binder() {

		val player = this@BackgroundPlayerService.player

		/** Shows a notification and keeps playing when no page is connected any more. */
		fun playInBackground() {
			val intent = Intent(this@BackgroundPlayerService, BackgroundPlayerService::class.java)
			startService(intent.setAction(ACTION_START_IN_BACKGROUND))
		}

		/** Call this once the video is visible again. */
		fun stopPlaybackInBackground() = this@BackgroundPlayerService.stopPlaybackInBackground()
	}
}

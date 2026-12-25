package com.yonn2222.zapp.player

import android.content.Context
import androidx.media3.cast.Cast
import androidx.media3.cast.DefaultCastOptionsProvider
import androidx.media3.cast.RemoteCastPlayer
import androidx.media3.cast.SessionAvailabilityListener
import androidx.mediarouter.media.MediaRouteSelector
import androidx.mediarouter.media.MediaRouter
import com.google.android.gms.cast.CastMediaControlIntent
import com.google.android.gms.cast.MediaStatus
import com.google.android.gms.cast.framework.media.RemoteMediaClient
import com.yonn2222.zapp.data.settings.AppSettings
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow

private const val SEARCH_FLAGS =
	MediaRouter.CALLBACK_FLAG_REQUEST_DISCOVERY or MediaRouter.CALLBACK_FLAG_PERFORM_ACTIVE_SCAN

/**
 * Plays with Google Cast on the standard receiver. Google does not let anybody switch off the usage data
 * of its library, so nothing of it starts before the user looks for a device.
 */
class GoogleCasting(private val context: Context, private val settings: AppSettings) :
	Casting, SessionAvailabilityListener {

	override val devices = MutableStateFlow(emptyList<CastDevice>())
	override val session = MutableStateFlow<CastSession?>(null)
	override val results = MutableSharedFlow<CastResult>(extraBufferCapacity = 1)

	private val router by lazy { MediaRouter.getInstance(context) }
	private val selector by lazy {
		MediaRouteSelector.Builder()
			.addControlCategory(
				CastMediaControlIntent.categoryForCast(DefaultCastOptionsProvider.APP_ID_DEFAULT_RECEIVER_WITH_DRM)
			)
			.build()
	}
	private val routerCallback = object : MediaRouter.Callback() {
		override fun onRouteAdded(router: MediaRouter, route: MediaRouter.RouteInfo) = updateDevices()
		override fun onRouteChanged(router: MediaRouter, route: MediaRouter.RouteInfo) = updateDevices()
		override fun onRouteRemoved(router: MediaRouter, route: MediaRouter.RouteInfo) = updateDevices()
	}

	private var remotePlayer: RemoteCastPlayer? = null
	private var remoteClient: RemoteMediaClient? = null

	/** The same status can be reported several times. */
	private var lastIdleReason: Int? = null

	private val statusCallback = object : RemoteMediaClient.Callback() {
		override fun onStatusUpdated() {
			val status = remoteClient?.mediaStatus?.takeIf { it.playerState == MediaStatus.PLAYER_STATE_IDLE }

			if (status?.idleReason == lastIdleReason) {
				return
			}
			lastIdleReason = status?.idleReason

			when (lastIdleReason) {
				MediaStatus.IDLE_REASON_FINISHED -> results.tryEmit(CastResult.Ended)
				MediaStatus.IDLE_REASON_ERROR -> results.tryEmit(CastResult.Failed)
			}
		}
	}

	override fun startSearch() {
		if (remotePlayer == null) {
			remotePlayer = createRemotePlayer()
		}
		router.addCallback(selector, routerCallback, SEARCH_FLAGS)
		updateDevices()
	}

	override fun stopSearch() = router.removeCallback(routerCallback)

	override fun connect(device: CastDevice) {
		router.routes.find { it.id == device.id }?.select()
	}

	override fun disconnect() {
		if (remotePlayer != null) {
			Cast.getSingletonInstance(context).endCurrentSession(true)
		}
	}

	override fun release() {
		remotePlayer?.let {
			stopSearch()
			disconnect()
			Cast.getSingletonInstance(context).removeSessionManagerListener(sessionEndListener)
			it.setSessionAvailabilityListener(null)
			it.release()
		}
	}

	private val sessionEndListener = SessionEndListener(onEnded = { session.value = null })

	/** Also when an interrupted session goes on, the television has kept playing then. */
	override fun onCastSessionAvailable() {
		remoteClient = Cast.getSingletonInstance(context).currentCastSession?.remoteMediaClient
		remoteClient?.registerCallback(statusCallback)
		if (session.value == null) {
			session.value = CastSession(router.selectedRoute.name, remotePlayer!!)
		}
	}

	override fun onCastSessionUnavailable() {
		remoteClient?.unregisterCallback(statusCallback)
		remoteClient = null
	}

	private fun createRemotePlayer(): RemoteCastPlayer {
		val cast = Cast.getSingletonInstance(context)
		cast.initialize()
		cast.addSessionManagerListener(sessionEndListener)
		val skipMillis = settings.skipSeconds.value.value * 1000L

		return RemoteCastPlayer.Builder(context)
			.setMediaItemConverter(CastItemConverter())
			.setTrackSelector(CastLanguageSelector())
			.setSeekBackIncrementMs(skipMillis)
			.setSeekForwardIncrementMs(skipMillis)
			.build()
			.also { it.setSessionAvailabilityListener(this) }
	}

	private fun updateDevices() {
		devices.value = router.routes
			.filter { it.matchesSelector(selector) }
			.map {
				val isConnecting = it.connectionState == MediaRouter.RouteInfo.CONNECTION_STATE_CONNECTING
				CastDevice(it.id, it.name, isConnecting)
			}
			.sortedBy { it.name }
	}
}

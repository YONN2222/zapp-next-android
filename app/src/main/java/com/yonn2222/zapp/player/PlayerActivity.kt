package com.yonn2222.zapp.player

import android.app.PictureInPictureParams
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.ServiceConnection
import android.content.pm.ActivityInfo
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.os.Build
import android.os.Bundle
import android.os.IBinder
import androidx.activity.OnBackPressedCallback
import androidx.activity.compose.setContent
import androidx.annotation.ChecksSdkIntAtLeast
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.core.content.IntentCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.lifecycleScope
import com.yonn2222.zapp.data.library.MediathekRepository
import com.yonn2222.zapp.data.live.ChannelRepository
import com.yonn2222.zapp.data.profiles.ActiveProfile
import com.yonn2222.zapp.data.settings.AppSettings
import com.yonn2222.zapp.player.ui.PlayerPageActions
import com.yonn2222.zapp.player.ui.PlayerScreen
import com.yonn2222.zapp.ui.main.MainActivity
import com.yonn2222.zapp.ui.settings.SettingsPage
import com.yonn2222.zapp.ui.theme.KinoTheme
import com.yonn2222.zapp.ui.theme.rememberAppearance
import com.yonn2222.zapp.util.IntentHelper
import com.yonn2222.zapp.util.ShortcutHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.koin.android.ext.android.inject

private const val EXTRA_PROFILE_ID = "profile_id"
private const val EXTRA_SHOW_ID = "show_id"
private const val EXTRA_CHANNEL_ID = "channel_id"
private const val EXTRA_LIVE_STREAM = "live_stream"

class PlayerActivity : AppCompatActivity() {

	companion object {

		/**
		 * @param showId id in the library, which all profiles share
		 * @param profileId only this one may play it
		 */
		fun getShowIntent(context: Context, showId: Int, profileId: String): Intent =
			Intent(context, PlayerActivity::class.java)
				.putExtra(EXTRA_SHOW_ID, showId)
				.putExtra(EXTRA_PROFILE_ID, profileId)

		fun getChannelIntent(context: Context, channelId: String): Intent =
			Intent(context, PlayerActivity::class.java)
				// shortcuts need an action
				.setAction(Intent.ACTION_VIEW)
				.putExtra(EXTRA_CHANNEL_ID, channelId)

		/** For everything that is already known to the player and for live streams of the catalog. */
		fun getStartIntent(context: Context, video: VideoInfo, profileId: String): Intent = when {
			video.channelId != null -> getChannelIntent(context, video.channelId)
			video.id != 0 -> getShowIntent(context, video.id, profileId)
			else -> Intent(context, PlayerActivity::class.java)
				.putExtra(EXTRA_LIVE_STREAM, video)
				.putExtra(EXTRA_PROFILE_ID, profileId)
		}
	}

	private val activeProfile: ActiveProfile by inject()
	private val settings: AppSettings by inject()
	private val mediathekRepository: MediathekRepository by inject()
	private val channelRepository: ChannelRepository by inject()

	private var binder by mutableStateOf<BackgroundPlayerService.Binder?>(null)
	private var isInPictureInPicture by mutableStateOf(false)
	private var wasInPictureInPicture = false
	private var loadJob: Job? = null
	private val leaveListener = ::finish
	private val pictureInPictureOnBack = object : OnBackPressedCallback(false) {
		override fun handleOnBackPressed() = enterPictureInPicture()
	}

	private val serviceConnection = object : ServiceConnection {

		override fun onServiceConnected(componentName: ComponentName, service: IBinder) {
			binder = service as BackgroundPlayerService.Binder
			service.stopPlaybackInBackground()
			loadVideoFromIntent()
		}

		override fun onServiceDisconnected(componentName: ComponentName) {
			binder = null
		}
	}

	override fun onCreate(savedInstanceState: Bundle?) {
		super.onCreate(savedInstanceState)
		activeProfile.addLeaveListener(leaveListener)
		hideSystemBars()

		onBackPressedDispatcher.addCallback(this, pictureInPictureOnBack)

		setContent {
			KinoTheme(rememberAppearance()) {
				binder?.let { binder ->
					val output by binder.player.output.collectAsState()
					LaunchedEffect(output) { allowPictureInPictureOnLeave(!binder.player.isCasting) }
					PlayerScreen(
						player = binder.player,
						isInPictureInPicture = isInPictureInPicture,
						pageActions = remember(binder) { createPageActions(binder) }
					)
				}
			}
		}
	}

	override fun onNewIntent(intent: Intent) {
		super.onNewIntent(intent)
		setIntent(intent)
		loadVideoFromIntent()
	}

	/** Before Android 11 the system shows its bars again as soon as another window, like a panel, was in front. */
	override fun onWindowFocusChanged(hasFocus: Boolean) {
		super.onWindowFocusChanged(hasFocus)
		if (hasFocus) hideSystemBars()
	}

	override fun onStart() {
		super.onStart()
		BackgroundPlayerService.bind(this, serviceConnection)
	}

	override fun onResume() {
		super.onResume()

		requestedOrientation = if (settings.locksLandscape.value.value) {
			ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
		} else {
			ActivityInfo.SCREEN_ORIENTATION_SENSOR
		}
	}

	override fun onStop() {
		super.onStop()
		loadJob?.cancel()
		// a television does not stop when somebody puts the phone away
		binder?.takeIf { it.player.isCasting }?.playInBackground()
		binder = null
		unbindService(serviceConnection)
	}

	override fun onDestroy() {
		activeProfile.removeLeaveListener(leaveListener)
		super.onDestroy()
	}

	override fun onPictureInPictureModeChanged(isInPictureInPictureMode: Boolean, newConfig: Configuration) {
		super.onPictureInPictureModeChanged(isInPictureInPictureMode, newConfig)
		isInPictureInPicture = isInPictureInPictureMode
		if (isInPictureInPictureMode) wasInPictureInPicture = true
	}

	override fun finish() {
		// meanwhile another app can be behind the small picture, but the video belongs to a page of this one
		if (wasInPictureInPicture && !isInPictureInPicture) {
			// like a tap on the icon of the app, its page stays as it is
			val app = Intent(this, MainActivity::class.java).setAction(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
			startActivity(app.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
		}
		super.finish()
	}

	private fun createPageActions(binder: BackgroundPlayerService.Binder) = PlayerPageActions(
		onClose = ::finish,
		onPictureInPicture = ::enterPictureInPicture.takeIf { supportsPictureInPicture() },
		onBackground = {
			binder.playInBackground()
			finish()
		},
		onShare = { binder.player.currentVideo.value?.let(::share) ?: Unit }.takeIf { !settings.isKids },
		onOtherApp = { binder.player.currentVideo.value?.let(::openInOtherApp) ?: Unit }.takeIf { !settings.isKids },
		onSettings = {
			startActivity(MainActivity.getSettingsIntent(this, activeProfile.id.value, SettingsPage.Playback))
			finish()
		}.takeIf { !settings.isKids }
	)

	private fun loadVideoFromIntent() {
		val player = binder?.player ?: return

		loadJob?.cancel()
		loadJob = lifecycleScope.launch {
			val video = getVideo(intent)

			if (video == null) {
				finish()
				return@launch
			}

			player.load(video)
			player.output.value.play()

			// the next episode or another channel, so the right one is opened when the user comes back
			player.currentVideo.filterNotNull().collect {
				intent = getStartIntent(this@PlayerActivity, it, activeProfile.id.value)
			}
		}
	}

	private suspend fun getVideo(intent: Intent): VideoInfo? {
		val channelId = intent.getStringExtra(EXTRA_CHANNEL_ID)
		val showId = intent.getIntExtra(EXTRA_SHOW_ID, 0)

		return when {
			channelId != null -> {
				ShortcutHelper.reportShortcutUsageGuarded(this, channelId)
				// reads files
				withContext(Dispatchers.IO) { channelRepository.findChannel(channelId) }?.let(VideoInfo::fromChannel)
			}
			// an old notification or one of the recent apps can belong to somebody else
			intent.getStringExtra(EXTRA_PROFILE_ID) != activeProfile.id.value -> null
			showId != 0 -> VideoInfo.fromShow(mediathekRepository.getPersistedShow(showId).first())
			else -> IntentCompat.getSerializableExtra(intent, EXTRA_LIVE_STREAM, VideoInfo::class.java)
		}
	}

	private fun hideSystemBars() {
		WindowCompat.setDecorFitsSystemWindows(window, false)
		WindowCompat.getInsetsController(window, window.decorView).apply {
			systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
			hide(WindowInsetsCompat.Type.systemBars())
		}
	}

	private fun share(video: VideoInfo) = IntentHelper.shareLink(this, video.websiteUrl ?: video.url, video.heading)

	private fun openInOtherApp(video: VideoInfo) = IntentHelper.playVideo(this, video.url, video.heading)

	@ChecksSdkIntAtLeast(api = Build.VERSION_CODES.O)
	private fun supportsPictureInPicture(): Boolean {
		return Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
			packageManager.hasSystemFeature(PackageManager.FEATURE_PICTURE_IN_PICTURE)
	}

	private fun enterPictureInPicture() {
		if (supportsPictureInPicture()) {
			enterPictureInPictureMode(PictureInPictureParams.Builder().build())
		}
	}

	/** @param isPlayingHere there is no picture to show while a television plays */
	private fun allowPictureInPictureOnLeave(isPlayingHere: Boolean) {
		val isAllowed = isPlayingHere && settings.pictureInPictureOnBack.value.value && supportsPictureInPicture()
		pictureInPictureOnBack.isEnabled = isAllowed

		if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && supportsPictureInPicture()) {
			// also when the user goes to the home screen
			setPictureInPictureParams(PictureInPictureParams.Builder().setAutoEnterEnabled(isAllowed).build())
		}
	}
}

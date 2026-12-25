package com.yonn2222.zapp.ui.main

import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.work.WorkManager
import com.yonn2222.zapp.data.catalog.PlayableVideo
import com.yonn2222.zapp.data.follow.FollowRepository
import com.yonn2222.zapp.data.follow.NewEpisodesWorker
import com.yonn2222.zapp.data.library.MediathekRepository
import com.yonn2222.zapp.data.live.ChannelRepository
import com.yonn2222.zapp.data.profiles.AppTarget
import com.yonn2222.zapp.data.profiles.ProfileStore
import com.yonn2222.zapp.data.settings.AppSettings
import com.yonn2222.zapp.data.usage.UsageEvent
import com.yonn2222.zapp.data.usage.UsageNumbers
import com.yonn2222.zapp.player.PlayerActivity
import com.yonn2222.zapp.ui.profiles.ProfilePages
import com.yonn2222.zapp.ui.profiles.ProfileRoot
import com.yonn2222.zapp.ui.settings.SettingsPage
import com.yonn2222.zapp.ui.theme.KinoTheme
import com.yonn2222.zapp.ui.theme.rememberAppearance
import com.yonn2222.zapp.widget.WidgetLink
import com.yonn2222.zapp.widget.parseWidgetLink
import kotlin.time.Duration.Companion.minutes
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.koin.android.ext.android.inject
import org.koin.androidx.viewmodel.ext.android.viewModel

private const val EXTRA_PROFILE_ID = "profile_id"
private const val EXTRA_ROUTE = "route"
private const val EXTRA_SERIES_ID = "series_id"
private const val EXTRA_EXPIRING_ID = "expiring_id"
private const val EXTRA_CHANNEL_ID = "channel_id"

/** For new episodes, so starting the app often does not ask the broadcasters each time. */
private val TIME_BETWEEN_CHECKS = 30.minutes

fun routesForIntents(isKids: Boolean): List<String> {
	val settingsRoutes = if (isKids) emptyList() else SettingsPage.entries.map { it.route }
	return settingsRoutes + Destination.MyList.route
}

/** Every intent names the profile that wants to open something, which is not always the active one. */
class MainActivity : AppCompatActivity() {

	companion object {

		fun getSettingsIntent(context: Context, profileId: String, page: SettingsPage): Intent =
			intent(context, profileId).putExtra(EXTRA_ROUTE, page.route)

		/** Starts the app fresh, so that going back from the list leads to the start page. */
		fun getMyListIntent(context: Context, profileId: String): Intent = intent(context, profileId)
			.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TASK)
			.putExtra(EXTRA_ROUTE, Destination.MyList.route)

		/** @param seriesId library id of a series the profile follows */
		fun getSeriesIntent(context: Context, profileId: String, seriesId: String): Intent =
			intent(context, profileId).putExtra(EXTRA_SERIES_ID, seriesId)

		/** @param libraryId of a video of [com.yonn2222.zapp.data.settings.AppSettings.expiryNotices] */
		fun getExpiringIntent(context: Context, profileId: String, libraryId: String): Intent =
			intent(context, profileId).putExtra(EXTRA_EXPIRING_ID, libraryId)

		fun getChannelIntent(context: Context, profileId: String, channelId: String): Intent =
			intent(context, profileId).putExtra(EXTRA_CHANNEL_ID, channelId)

		private fun intent(context: Context, profileId: String) = Intent(context, MainActivity::class.java)
			.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
			.putExtra(EXTRA_PROFILE_ID, profileId)
	}

	private val playbackViewModel: PlaybackViewModel by viewModel()
	private val profilePages: ProfilePages by viewModels()
	private val profiles: ProfileStore by inject()
	private val followRepository: FollowRepository by inject()
	private val usageNumbers: UsageNumbers by inject()
	private val settings: AppSettings by inject()
	private val mediathekRepository: MediathekRepository by inject()
	private val channelRepository: ChannelRepository by inject()
	private var requestedRoute by mutableStateOf<String?>(null)

	override fun onCreate(savedInstanceState: Bundle?) {
		val darkBars = SystemBarStyle.dark(Color.TRANSPARENT)
		enableEdgeToEdge(statusBarStyle = darkBars, navigationBarStyle = darkBars)

		super.onCreate(savedInstanceState)

		if (savedInstanceState == null) {
			requestTarget(intent)
			usageNumbers.count(UsageEvent.AppStarted)
			lookForNewEpisodes()
		}

		setContent {
			val activeProfileId by profiles.activeId.collectAsState()

			KinoTheme(rememberAppearance()) {
				ProfileRoot(profiles, profilePages) { profileId ->
					// the pages of the old profile are still there for a moment
					val route = requestedRoute.takeIf { profileId == activeProfileId }
					MainScreen(playbackViewModel, route, onRouteOpened = { requestedRoute = null })
				}
			}
		}

		lifecycleScope.launch {
			// the system does not allow opening the player from the background
			repeatOnLifecycle(Lifecycle.State.STARTED) {
				launch { playbackViewModel.readyVideos.collect(::openPlayer) }
				profiles.target.filterNotNull().collect(::openTarget)
			}
		}
	}

	override fun onNewIntent(intent: Intent) {
		super.onNewIntent(intent)
		requestTarget(intent)
	}

	override fun onStop() {
		super.onStop()
		usageNumbers.sendWaitingEvents()

		if (!isChangingConfigurations) {
			playbackViewModel.cancel()
		}
	}

	private fun requestTarget(intent: Intent) {
		// opening the app from the list of recent apps must not repeat an old tap on a widget or notification
		if (intent.flags and Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY != 0) {
			return
		}

		val widgetTarget = widgetTarget(intent)
		if (widgetTarget != null) {
			profiles.requestInActiveProfile(widgetTarget)
			return
		}

		val profileId = intent.getStringExtra(EXTRA_PROFILE_ID) ?: return
		val target = intent.getStringExtra(EXTRA_ROUTE)?.let(AppTarget::Page)
			?: intent.getStringExtra(EXTRA_SERIES_ID)?.let(AppTarget::Series)
			?: intent.getStringExtra(EXTRA_EXPIRING_ID)?.let(AppTarget::Expiring)
			?: intent.getStringExtra(EXTRA_CHANNEL_ID)?.let(AppTarget::Channel)
			?: return

		profiles.request(profileId, target)
	}

	private fun widgetTarget(intent: Intent): AppTarget? {
		return when (val link = parseWidgetLink(intent.data)) {
			is WidgetLink.Started -> AppTarget.Started(link.id)
			is WidgetLink.Channel -> AppTarget.Channel(link.id)
			null -> null
		}
	}

	/** Other apps can also start this activity, so only what is known in this profile is opened. */
	private fun openTarget(target: AppTarget) {
		profiles.forgetTarget()

		when (target) {
			is AppTarget.Channel -> openChannel(target.id)
			is AppTarget.Started -> resume(target.libraryId)
			is AppTarget.Page -> requestedRoute = target.route.takeIf { it in routesForIntents(settings.isKids) }
			is AppTarget.Series -> {
				val series = followRepository.series.value.find { it.item.libraryId == target.libraryId }
				requestedRoute = series?.let { detailsRoute(it.item) }
			}
			is AppTarget.Expiring -> {
				val notice = settings.expiryNotices.value.value[profiles.activeId.value]
				val item = notice?.items.orEmpty().find { it.libraryId == target.libraryId }
				requestedRoute = item?.let(::detailsRoute)
			}
		}
	}

	private fun openChannel(id: String) {
		lifecycleScope.launch {
			// reads files
			val channel = withContext(Dispatchers.IO) { channelRepository.getChannelList()[id] }
			if (channel != null) startActivity(PlayerActivity.getChannelIntent(this@MainActivity, id))
		}
	}

	private fun resume(libraryId: String) {
		lifecycleScope.launch {
			mediathekRepository.getStartedShows().first()
				.find { it.mediathekShow.apiId == libraryId }
				?.let(playbackViewModel::resume)
		}
	}

	/**
	 * Only when the app is opened: widgets also start the process, and that must not ask the
	 * broadcasters each time. Unit tests run without WorkManager.
	 */
	private fun lookForNewEpisodes() {
		val age = System.currentTimeMillis() - settings.episodesCheckedAt.value.value
		val isChecked = age in 0 until TIME_BETWEEN_CHECKS.inWholeMilliseconds
		val isAnythingFollowed = profiles.profiles.value.any { settings.of(it.id).followedSeries.value.value.isNotEmpty() }

		if (WorkManager.isInitialized() && isAnythingFollowed && !isChecked) {
			// the first pages of the app are loaded before the episodes
			NewEpisodesWorker.start(this, delay = 1.minutes)
		}
	}

	private fun openPlayer(video: PlayableVideo) {
		val profileId = profiles.activeId.value
		val intent = when (video) {
			is PlayableVideo.Saved -> PlayerActivity.getShowIntent(this, video.showId, profileId)
			is PlayableVideo.Live -> PlayerActivity.getStartIntent(this, video.videoInfo, profileId)
		}
		startActivity(intent)
	}
}

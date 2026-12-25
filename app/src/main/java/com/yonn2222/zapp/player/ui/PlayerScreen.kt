package com.yonn2222.zapp.player.ui

import androidx.activity.compose.BackHandler
import androidx.activity.compose.LocalActivity
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.InputMode
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInputModeManager
import androidx.compose.ui.platform.LocalView
import androidx.media3.common.util.Util
import com.yonn2222.zapp.data.catalog.ChannelTable
import com.yonn2222.zapp.data.catalog.united.UnitedCatalog
import com.yonn2222.zapp.data.live.program.ProgramShow
import com.yonn2222.zapp.data.settings.AppSettings
import com.yonn2222.zapp.player.Player
import com.yonn2222.zapp.player.PlayerError
import com.yonn2222.zapp.player.VideoInfo
import com.yonn2222.zapp.ui.components.isScreenReaderOn
import org.koin.compose.koinInject

private const val FADE_MILLIS = 200

/** @param onPictureInPicture null if the device does not support it */
class PlayerPageActions(
	val onClose: () -> Unit,
	val onPictureInPicture: (() -> Unit)?,
	val onBackground: () -> Unit,

	// null in a kids profile
	val onShare: (() -> Unit)?,
	val onOtherApp: (() -> Unit)?,
	val onSettings: (() -> Unit)?
)

@Composable
fun PlayerScreen(player: Player, isInPictureInPicture: Boolean, pageActions: PlayerPageActions) {
	val video = player.currentVideo.collectAsState().value ?: return
	val asksForMobileData by player.asksForMobileData.collectAsState()
	val nextEpisode by player.nextEpisodes.next.collectAsState()
	val error by player.error.collectAsState()
	val output by player.output.collectAsState()
	val television = televisionName(player)
	val playback = rememberPlaybackState(output)
	val state = rememberPlayerScreenState(player.sleepTimer) { it.openPanel != null || asksForMobileData }
	val show = currentShow(video.channelId)

	val isPanelOpen = state.openPanel != null || asksForMobileData
	val staysVisible = isScreenReaderOn(LocalContext.current) || error != null || playback.isEnded
	val hasControls = !isInPictureInPicture && !isPanelOpen && nextEpisode?.error == null &&
		(state.wantsControls || staysVisible)
	val nextEpisodeCard = nextEpisode.takeIf { !hasControls && (it?.secondsLeft != null || it?.error != null) }

	KeepScreenOn(playback.isPlaying && error == null && television == null)
	FocusWithoutControls(state, hasControls, isPanelOpen || nextEpisodeCard != null, player) {
		VideoSurface(output, isZoomed(), areControlsVisible = hasControls)
		television?.takeIf { !hasControls }?.let { PlayingOnTelevision(it, Modifier.align(Alignment.Center)) }

		if (!isInPictureInPicture) {
			TouchArea(player, state, hasLevelSwipes = !hasControls && television == null, isDimmed = isPanelOpen)
			AnimatedVisibility(hasControls, enter = fadeIn(tween(FADE_MILLIS)), exit = fadeOut(tween(FADE_MILLIS))) {
				ConnectedControls(player, video, show, error, playback, state, pageActions)
			}
			state.hint?.let { PlayerHintView(it) }
			nextEpisodeCard?.takeUnless { isPanelOpen }?.let {
				NextEpisodeCard(
					state = it,
					series = video?.heading,
					onPlayClick = player.nextEpisodes::playNow,
					onCancelClick = player.nextEpisodes::cancel,
					modifier = Modifier.align(Alignment.BottomEnd)
				)
			}
		}
	}

	if (!isInPictureInPicture) {
		OpenPanel(player, state, show, asksForMobileData, pageActions)
	}
}

/** Gives the video the focus when nothing else can have it, so the keys of a remote control always work. */
@Composable
private fun FocusWithoutControls(
	state: PlayerScreenState,
	hasControls: Boolean,
	hasOtherContent: Boolean,
	player: Player,
	content: @Composable BoxScope.() -> Unit
) {
	val focusRequester = remember { FocusRequester() }
	val usesKeys = LocalInputModeManager.current.inputMode == InputMode.Keyboard

	LaunchedEffect(hasControls, hasOtherContent) {
		if (!hasControls && !hasOtherContent) focusRequester.requestFocus()
	}
	BackHandler(enabled = usesKeys && hasControls && state.wantsControls) { state.wantsControls = false }

	Box(
		modifier = Modifier
			.fillMaxSize()
			.background(Color.Black)
			.countInteractions(state)
			.keysWithoutControls(
				isActive = !hasControls && !hasOtherContent,
				onSkip = { player.skip(it, state) },
				onShow = { state.wantsControls = true }
			)
			.focusRequester(focusRequester)
			.focusable(),
		content = content
	)
}

/** Between the video and the controls. */
@Composable
private fun TouchArea(player: Player, state: PlayerScreenState, hasLevelSwipes: Boolean, isDimmed: Boolean) {
	val activity = LocalActivity.current!!
	val settings: AppSettings = koinInject()

	Spacer(
		Modifier
			.fillMaxSize()
			.background(if (isDimmed) Color.Black.copy(alpha = 0.3f) else Color.Transparent)
			.playerTouches(
				onTap = remember(state) { { state.wantsControls = !state.wantsControls } },
				onDoubleTap = remember(player) { { player.skip(it, state) } },
				onZoom = remember(state) {
					{
						settings.zoomsVideo.set(it)
						state.hint = PlayerHint.Zoom(it)
					}
				}
			)
			.levelSwipes(isEnabled = hasLevelSwipes) { level, value ->
				activity.setLevel(level, value)
				state.hint = PlayerHint.LevelChange(level, value)
			}
	)
}

@Composable
private fun ConnectedControls(
	player: Player,
	video: VideoInfo,
	show: ProgramShow?,
	error: PlayerError?,
	playback: PlaybackState,
	state: PlayerScreenState,
	pageActions: PlayerPageActions,
	settings: AppSettings = koinInject(),
	unitedCatalog: UnitedCatalog = koinInject(),
	channelTable: ChannelTable = koinInject()
) {
	// only says something if the video could also come from somebody else
	val source = video.channel
		?.takeIf { video.apiId?.let(unitedCatalog::hasSeveralOffers) == true }
		?.let(channelTable::nameOf)
	val languages by player.languages.options.collectAsState()
	val nextEpisode by player.nextEpisodes.next.collectAsState()
	val skipSeconds by settings.skipSeconds.value.collectAsState()
	val neighbours by rememberUpdatedState(channelNeighbours(video.channelId))

	val output by player.output.collectAsState()
	val television = televisionName(player)

	fun onAction(action: PlayerAction) = when (action) {
		PlayerAction.Close -> pageActions.onClose()
		PlayerAction.PictureInPicture -> pageActions.onPictureInPicture!!.invoke()
		PlayerAction.ShowMore -> state.openPanel = PlayerPanel.More
		PlayerAction.ShowCasting -> state.openPanel = PlayerPanel.Casting
		PlayerAction.PlayOrPause -> Util.handlePlayPauseButtonAction(output).let {}
		PlayerAction.SkipBack -> output.seekBack()
		PlayerAction.SkipForward -> output.seekForward()
		PlayerAction.PreviousChannel -> player.load(VideoInfo.fromChannel(neighbours.previous!!))
		PlayerAction.NextChannel -> player.load(VideoInfo.fromChannel(neighbours.next!!))
		PlayerAction.ShowLanguages -> state.openPanel = PlayerPanel.Languages
		PlayerAction.ShowSleepTimer -> state.openPanel = PlayerPanel.SleepTimer
		PlayerAction.PlayNextEpisode -> player.nextEpisodes.playNow()
		PlayerAction.GoToLiveEdge -> {
			output.seekToDefaultPosition()
			output.play()
		}
		PlayerAction.Retry -> player.retry()
	}

	PlayerControls(
		content = ControlsContent(
			title = video.heading,
			subtitle = if (video.channelId == null) {
				listOfNotNull(video.episodeTitle, source).joinToString(", ").ifEmpty { null }
			} else {
				show?.title
			},
			television = television,
			canCast = player.casting != null,
			isLive = !video.hasDuration,
			skipSeconds = skipSeconds,
			hasPictureInPicture = pageActions.onPictureInPicture != null && television == null,
			hasPreviousChannel = neighbours.previous != null,
			hasNextChannel = neighbours.next != null,
			hasLanguages = languages.hasChoice,
			hasNextEpisode = nextEpisode != null,
			timeUntilSleep = timeUntilSleep(player.sleepTimer),
			error = error
		),
		playback = playback,
		onAction = ::onAction,
		onSeek = output::seekTo
	)
}

@Composable
private fun isZoomed(settings: AppSettings = koinInject()): Boolean = settings.zoomsVideo.value.collectAsState().value

/** Live streams have nothing to jump to. */
private fun Player.skip(isForward: Boolean, state: PlayerScreenState) {
	if (currentVideo.value?.hasDuration == true) {
		val output = output.value
		if (isForward) output.seekForward() else output.seekBack()
		state.showJump(isForward, seconds = (output.seekForwardIncrement / 1000).toInt())
	}
}

@Composable
private fun KeepScreenOn(isOn: Boolean) {
	val view = LocalView.current

	DisposableEffect(view, isOn) {
		view.keepScreenOn = isOn
		onDispose { view.keepScreenOn = false }
	}
}

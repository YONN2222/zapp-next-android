package com.yonn2222.zapp.player.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.media3.common.C
import androidx.media3.common.Player
import androidx.media3.common.util.Util
import kotlin.time.Duration.Companion.milliseconds
import kotlinx.coroutines.delay

private val UPDATE_INTERVAL = 250.milliseconds

/** The usual distance to the live edge is up to half a minute. */
private const val LIVE_EDGE_MILLIS = 45_000

/** What the controls show of the player. */
@Stable
class PlaybackState(private val player: Player) : Player.Listener {

	/** False if a tap on the big button would start the video, also at its end. */
	var isPlaying by mutableStateOf(false)
		private set
	var isLoading by mutableStateOf(false)
		private set
	var isEnded by mutableStateOf(false)
		private set
	var positionMillis by mutableLongStateOf(0)
		private set

	/** 0 while it is unknown. */
	var durationMillis by mutableLongStateOf(0)
		private set
	var isAtLiveEdge by mutableStateOf(true)
		private set

	init {
		update()
	}

	override fun onEvents(player: Player, events: Player.Events) = update()

	fun update() {
		isPlaying = !Util.shouldShowPlayButton(player)
		isLoading = player.playbackState == Player.STATE_BUFFERING || player.playbackState == Player.STATE_IDLE
		isEnded = player.playbackState == Player.STATE_ENDED
		positionMillis = player.currentPosition
		durationMillis = player.duration.coerceAtLeast(0)
		isAtLiveEdge = player.currentLiveOffset == C.TIME_UNSET || player.currentLiveOffset < LIVE_EDGE_MILLIS
	}
}

@Composable
fun rememberPlaybackState(player: Player): PlaybackState {
	val state = remember(player) { PlaybackState(player) }

	DisposableEffect(state) {
		player.addListener(state)
		onDispose { player.removeListener(state) }
	}
	LaunchedEffect(state) {
		while (true) {
			delay(UPDATE_INTERVAL)
			state.update()
		}
	}

	return state
}

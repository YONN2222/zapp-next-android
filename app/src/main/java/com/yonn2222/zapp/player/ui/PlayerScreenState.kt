package com.yonn2222.zapp.player.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import com.yonn2222.zapp.player.SleepTimer
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest

private val CONTROLS_DURATION = 3.seconds
private val HINT_DURATION = 800.milliseconds
private val PANEL_BEFORE_SLEEP = 10.seconds

enum class PlayerPanel { Languages, SleepTimer, Casting, More, Program }

/** What is open above the video. */
@Stable
class PlayerScreenState {

	/** The controls hide by themselves after a short time without any touch or key. */
	var wantsControls by mutableStateOf(true)
	var openPanel by mutableStateOf<PlayerPanel?>(null)
	var hint by mutableStateOf<PlayerHint?>(null)

	/** Changes with every touch and key. */
	var interactionCount by mutableIntStateOf(0)

	/** A finger can rest, for example on the timeline. */
	var isTouched by mutableStateOf(false)

	fun showJump(isForward: Boolean, seconds: Int) {
		val previousCount = (hint as? PlayerHint.Jump)?.count ?: 0
		hint = PlayerHint.Jump(isForward, seconds, previousCount + 1)
	}
}

/** @param isPanelOpen the controls come back when it closes */
@Composable
fun rememberPlayerScreenState(sleepTimer: SleepTimer, isPanelOpen: (PlayerScreenState) -> Boolean): PlayerScreenState {
	val state = remember { PlayerScreenState() }
	val isPaused = isPanelOpen(state)

	LaunchedEffect(state.wantsControls, isPaused) {
		if (!isPaused) {
			// read here, otherwise every movement of a finger would build the whole player again
			snapshotFlow { state.interactionCount to state.isTouched }.collectLatest { (_, isTouched) ->
				if (!isTouched) {
					delay(CONTROLS_DURATION)
					state.wantsControls = false
				}
			}
		}
	}
	LaunchedEffect(state.hint) {
		delay(HINT_DURATION)
		state.hint = null
	}
	LaunchedEffect(sleepTimer) {
		sleepTimer.endMillis.collectLatest { endMillis ->
			if (endMillis != null) {
				delay(sleepTimer.timeLeft - PANEL_BEFORE_SLEEP)
				// the user can still ask for more time
				state.openPanel = PlayerPanel.SleepTimer
			}
		}
	}

	return state
}

/** Counts touches and keys before anything below handles them. */
fun Modifier.countInteractions(state: PlayerScreenState): Modifier = this
	.onPreviewKeyEvent {
		state.interactionCount++
		false
	}
	.pointerInput(state) {
		awaitPointerEventScope {
			while (true) {
				val event = awaitPointerEvent(PointerEventPass.Initial)
				state.isTouched = event.changes.any { it.pressed }
				state.interactionCount++
			}
		}
	}

/** While only the video is visible, left and right jump and all other keys of the D-pad show the controls. */
fun Modifier.keysWithoutControls(isActive: Boolean, onSkip: (isForward: Boolean) -> Unit, onShow: () -> Unit): Modifier {
	return onPreviewKeyEvent { event ->
		val isKeyDown = event.type == KeyEventType.KeyDown

		when {
			!isActive -> false
			event.key == Key.DirectionLeft || event.key == Key.DirectionRight -> {
				if (isKeyDown) onSkip(event.key == Key.DirectionRight)
				true
			}
			event.key in setOf(Key.DirectionCenter, Key.Enter, Key.DirectionUp, Key.DirectionDown) -> {
				// not before the key is released, otherwise it would also press the button that gets the focus
				if (!isKeyDown) onShow()
				true
			}
			else -> false
		}
	}
}

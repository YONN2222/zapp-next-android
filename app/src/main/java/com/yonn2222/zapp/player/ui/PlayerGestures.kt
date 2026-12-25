package com.yonn2222.zapp.player.ui

import android.app.Activity
import android.media.AudioManager
import android.view.WindowManager
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitTouchSlopOrCancellation
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.PointerInputScope
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.unit.dp
import androidx.core.content.getSystemService

private val SIDE_WIDTH = 120.dp

/** The system opens its bars with a swipe from the top or the bottom. */
private val AREA_OF_THE_SYSTEM = 48.dp
private const val ZOOM_THRESHOLD = 1.15f

/** What a vertical swipe at the edge of the screen changes. */
enum class Level { Brightness, Volume }

/**
 * @param onDoubleTap true for the right half
 * @param onZoom true for fingers that move apart
 */
fun Modifier.playerTouches(
	onTap: () -> Unit,
	onDoubleTap: (isForward: Boolean) -> Unit,
	onZoom: (isLarger: Boolean) -> Unit
): Modifier = this
	.pointerInput(Unit) {
		// a swipe, for example the one that shows the system bars, is no tap
		awaitEachGesture {
			val down = awaitFirstDown(requireUnconsumed = false)
			awaitTouchSlopOrCancellation(down.id) { change, _ -> change.consume() }
		}
	}
	.pointerInput(onTap, onDoubleTap) {
		detectTapGestures(
			onTap = { onTap() },
			onDoubleTap = { onDoubleTap(it.x > size.width / 2) }
		)
	}
	.pointerInput(onZoom) { detectPinch(onZoom) }

/**
 * Swipes at the left edge change the brightness, at the right edge the volume.
 *
 * @param onChange gets a value between 0 and 1
 */
fun Modifier.levelSwipes(isEnabled: Boolean, onChange: (Level, Float) -> Unit): Modifier = pointerInput(isEnabled) {
	var level: Level? = null

	if (isEnabled) {
		detectVerticalDragGestures(onDragStart = { level = levelAt(it) }) { change, _ ->
			level?.let {
				// a wider range than needed, so both ends are easy to reach
				val share = (1 - change.position.y / size.height) * 1.2f - 0.1f
				onChange(it, share.coerceIn(0f, 1f))
				change.consume()
			}
		}
	}
}

private fun PointerInputScope.levelAt(position: Offset): Level? = when {
	position.y < AREA_OF_THE_SYSTEM.toPx() || position.y > size.height - AREA_OF_THE_SYSTEM.toPx() -> null
	position.x < SIDE_WIDTH.toPx() -> Level.Brightness
	position.x > size.width - SIDE_WIDTH.toPx() -> Level.Volume
	else -> null
}

private suspend fun PointerInputScope.detectPinch(onZoom: (isLarger: Boolean) -> Unit) = awaitEachGesture {
	var zoom = 1f
	var isDone = false
	awaitFirstDown(requireUnconsumed = false)

	do {
		val event = awaitPointerEvent()

		if (event.changes.size > 1) {
			zoom *= event.calculateZoom()
			// two fingers are neither a tap nor a swipe
			event.changes.forEach { if (it.positionChanged()) it.consume() }
		}
		if (!isDone && (zoom > ZOOM_THRESHOLD || zoom < 1 / ZOOM_THRESHOLD)) {
			isDone = true
			onZoom(zoom > 1)
		}
	} while (event.changes.any { it.pressed })
}

/** @param value between 0 and 1 */
fun Activity.setLevel(level: Level, value: Float) = when (level) {
	Level.Brightness -> window.attributes = window.attributes.apply {
		// the lowest value would switch the display off on some devices
		screenBrightness = value.coerceIn(0.01f, WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_FULL)
	}

	Level.Volume -> {
		val audioManager = getSystemService<AudioManager>()!!
		val maxVolume = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
		audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, (value * maxVolume).toInt(), 0)
	}
}

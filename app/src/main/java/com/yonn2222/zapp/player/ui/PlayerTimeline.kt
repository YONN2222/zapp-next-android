package com.yonn2222.zapp.player.ui

import android.text.format.DateUtils
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.PointerInputScope
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import com.yonn2222.zapp.R
import com.yonn2222.zapp.ui.components.clearGlass
import com.yonn2222.zapp.ui.components.focusRing
import com.yonn2222.zapp.ui.components.kinoClickable
import com.yonn2222.zapp.ui.theme.KinoColors
import com.yonn2222.zapp.ui.theme.KinoShapes
import com.yonn2222.zapp.ui.theme.KinoType

/** Elapsed time, track and remaining time. */
@Composable
fun PlayerTimeline(playback: PlaybackState, onSeek: (Long) -> Unit, onSkip: (isForward: Boolean) -> Unit) {
	// where the finger is, null while it does not touch the track
	var draggedMillis by remember { mutableStateOf<Long?>(null) }
	val position = draggedMillis ?: playback.positionMillis
	val duration = playback.durationMillis

	TimelineCapsule {
		TimeText(formatTime(position))
		SeekTrack(
			positionMillis = position,
			durationMillis = duration,
			onDrag = { draggedMillis = it },
			onSeek = {
				draggedMillis = null
				onSeek(it)
			},
			onSkip = onSkip
		)
		TimeText("-${formatTime(duration - position)}")
	}
}

/** Instead of the times. Leads back to the present after a pause. */
@Composable
fun LiveMarker(isAtLiveEdge: Boolean, onClick: () -> Unit) {
	TimelineCapsule {
		Row(
			modifier = Modifier
				.kinoClickable(KinoShapes.Capsule, isEnabled = !isAtLiveEdge, onClick = onClick)
				.fillMaxHeight()
				.padding(horizontal = 4.dp),
			horizontalArrangement = Arrangement.spacedBy(8.dp),
			verticalAlignment = Alignment.CenterVertically
		) {
			Spacer(
				Modifier
					.size(8.dp)
					.background(if (isAtLiveEdge) KinoColors.Signal else KinoColors.InactiveDot, CircleShape)
			)
			Text(stringResource(R.string.nav_live), style = KinoType.Button)
		}
	}
}

@Composable
private fun TimelineCapsule(content: @Composable RowScope.() -> Unit) {
	Row(
		modifier = Modifier
			.fillMaxWidth()
			.clearGlass(KinoShapes.Capsule)
			.height(48.dp)
			.padding(horizontal = 18.dp),
		horizontalArrangement = Arrangement.spacedBy(12.dp),
		verticalAlignment = Alignment.CenterVertically,
		content = content
	)
}

/** The track already tells the position to screen readers. */
@Composable
private fun TimeText(text: String) {
	Text(text, Modifier.clearAndSetSemantics {}, style = KinoType.TimeCode)
}

@Composable
private fun RowScope.SeekTrack(
	positionMillis: Long,
	durationMillis: Long,
	onDrag: (Long) -> Unit,
	onSeek: (Long) -> Unit,
	onSkip: (isForward: Boolean) -> Unit
) {
	val currentOnDrag by rememberUpdatedState(onDrag)
	val currentOnSeek by rememberUpdatedState(onSeek)
	val interactionSource = remember { MutableInteractionSource() }
	val isFocused by interactionSource.collectIsFocusedAsState()
	val share = if (durationMillis > 0) (positionMillis.toFloat() / durationMillis).coerceIn(0f, 1f) else 0f
	val description = stringResource(R.string.player_position)
	val spokenPosition = stringResource(
		R.string.player_position_of, formatTime(positionMillis), formatTime(durationMillis)
	)

	Canvas(
		Modifier
			.weight(1f)
			.fillMaxHeight()
			.semantics {
				contentDescription = description
				stateDescription = spokenPosition
				progressBarRangeInfo = ProgressBarRangeInfo(share, 0f..1f)
				setProgress { target ->
					currentOnSeek((target * durationMillis).toLong())
					true
				}
			}
			.onKeyEvent { event ->
				val isForward = event.key == Key.DirectionRight
				val isSkip = isForward || event.key == Key.DirectionLeft
				if (isSkip && event.type == KeyEventType.KeyDown) onSkip(isForward)
				isSkip
			}
			.then(if (isFocused) Modifier.focusRing(KinoShapes.Capsule) else Modifier)
			.focusable(durationMillis > 0, interactionSource)
			.pointerInput(durationMillis) {
				if (durationMillis > 0) {
					detectSeek(durationMillis, { currentOnDrag(it) }, { currentOnSeek(it) })
				}
			}
	) {
		val start = Offset(0f, center.y)
		val current = Offset(size.width * share, center.y)
		drawLine(KinoColors.PlayerTrack, start, Offset(size.width, center.y), 5.dp.toPx(), StrokeCap.Round)
		drawLine(KinoColors.Text, start, current, 5.dp.toPx(), StrokeCap.Round)
		drawCircle(KinoColors.Text, radius = 7.5.dp.toPx(), center = current)
	}
}

private suspend fun PointerInputScope.detectSeek(
	durationMillis: Long,
	onDrag: (Long) -> Unit,
	onSeek: (Long) -> Unit
) = awaitEachGesture {
	fun millisAt(x: Float) = ((x / size.width).coerceIn(0f, 1f) * durationMillis).toLong()

	val down = awaitFirstDown()
	down.consume()
	var target = millisAt(down.position.x)
	onDrag(target)

	do {
		val change = awaitPointerEvent().changes.first()
		change.consume()
		target = millisAt(change.position.x)
		onDrag(target)
	} while (change.pressed)

	onSeek(target)
}

private fun formatTime(millis: Long): String = DateUtils.formatElapsedTime(millis.coerceAtLeast(0) / 1000)

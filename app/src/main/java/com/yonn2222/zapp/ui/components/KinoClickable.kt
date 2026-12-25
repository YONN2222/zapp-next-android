package com.yonn2222.zapp.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.yonn2222.zapp.ui.television.remembersFocus
import com.yonn2222.zapp.ui.theme.KinoColors
import com.yonn2222.zapp.ui.theme.isTelevision

private val RING_WIDTH = 3.dp
private val RING_GAP = 3.dp

private const val PRESS_DURATION = 120
private const val SHRINK_WHEN_PRESSED = 0.04f
private const val LIGHT_WHEN_PRESSED = 0.12f
private const val GROW_WHEN_FOCUSED = 0.04f

/** Wide rows would grow out of the page. */
private val MAX_GROWTH = 8.dp

/**
 * Clickable that gives way when pressed, with a white ring around it when focused by remote control
 * or keyboard. Has to come before the background, so the background moves too.
 */
@Composable
fun Modifier.kinoClickable(
	shape: Shape,
	role: Role = Role.Button,
	isEnabled: Boolean = true,
	longClickLabel: String? = null,
	onLongClick: (() -> Unit)? = null,
	onClick: () -> Unit
): Modifier {
	val interactionSource = remember { MutableInteractionSource() }
	val isFocused by interactionSource.collectIsFocusedAsState()
	val isPressed by interactionSource.collectIsPressedAsState()
	val pressed by animateFloatAsState(if (isPressed) 1f else 0f, tween(PRESS_DURATION))
	val focused by animateFloatAsState(if (isFocused && isTelevision()) 1f else 0f, tween(PRESS_DURATION))

	return this
		.graphicsLayer {
			val growth = minOf(GROW_WHEN_FOCUSED, MAX_GROWTH.toPx() / size.width)
			scaleX = 1 - SHRINK_WHEN_PRESSED * pressed + growth * focused
			scaleY = scaleX
		}
		.then(if (isFocused) Modifier.focusRing(shape) else Modifier)
		.drawWithContent {
			drawContent()

			if (pressed > 0) {
				val outline = shape.createOutline(size, layoutDirection, this)
				drawOutline(outline, Color.White, alpha = LIGHT_WHEN_PRESSED * pressed)
			}
		}
		.remembersFocus()
		.combinedClickable(
			interactionSource = interactionSource,
			indication = null,
			enabled = isEnabled,
			role = role,
			onLongClickLabel = longClickLabel,
			onLongClick = onLongClick,
			onClick = onClick
		)
}

/** Outside with a gap, so it is also visible around white buttons. */
fun Modifier.focusRing(shape: Shape) = drawWithContent {
	drawContent()

	val distance = (RING_GAP + RING_WIDTH / 2).toPx()
	val ringSize = Size(size.width + 2 * distance, size.height + 2 * distance)

	translate(left = -distance, top = -distance) {
		drawOutline(
			outline = shape.createOutline(ringSize, layoutDirection, this),
			color = KinoColors.Text,
			style = Stroke(RING_WIDTH.toPx())
		)
	}
}

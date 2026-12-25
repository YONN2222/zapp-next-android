package com.yonn2222.zapp.ui.components.panel

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.input.InputMode
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalInputModeManager
import com.yonn2222.zapp.ui.components.focusRing
import com.yonn2222.zapp.ui.theme.KinoShapes
import kotlinx.coroutines.launch

private const val STEP = 0.6f

/** What scrolls in a [GlassPanel]. */
class PanelScroll(val state: ScrollState) {
	var viewport: LayoutCoordinates? = null

	/** False before the first layout, then the length is not known yet. */
	val canScroll: Boolean
		get() = state.maxValue in 1 until Int.MAX_VALUE

	/** @return how far the panel has to scroll until the next part of this text is visible, 0 if all of it was */
	fun distanceToRest(text: LayoutCoordinates, isDown: Boolean): Float {
		val top = text.positionInRoot().y - viewport!!.positionInRoot().y
		val step = state.viewportSize * STEP

		return if (isDown) {
			(top + text.size.height - state.viewportSize).coerceIn(0f, step)
		} else {
			top.coerceIn(-step, 0f)
		}
	}
}

val LocalPanelScroll = staticCompositionLocalOf<PanelScroll?> { null }

/** For texts: without fingers a panel only scrolls to what has the focus, and the arrows go through long ones. */
@Composable
fun Modifier.readableWithKeys(): Modifier {
	val scroll = LocalPanelScroll.current ?: return this
	val inputModeManager = LocalInputModeManager.current
	val interactionSource = remember { MutableInteractionSource() }
	val isFocused by interactionSource.collectIsFocusedAsState()
	val scope = rememberCoroutineScope()
	val place = remember { arrayOfNulls<LayoutCoordinates>(1) }

	return this
		.onPlaced { place[0] = it }
		.then(if (isFocused) Modifier.focusRing(KinoShapes.Cover) else Modifier)
		.onKeyEvent { event ->
			val isArrow = event.key == Key.DirectionDown || event.key == Key.DirectionUp
			if (!isArrow || event.type != KeyEventType.KeyDown) return@onKeyEvent false

			val distance = scroll.distanceToRest(place[0]!!, isDown = event.key == Key.DirectionDown)
			if (distance != 0f) scope.launch { scroll.state.animateScrollBy(distance) }
			distance != 0f
		}
		.focusProperties { canFocus = scroll.canScroll && inputModeManager.inputMode == InputMode.Keyboard }
		.focusable(interactionSource = interactionSource)
}

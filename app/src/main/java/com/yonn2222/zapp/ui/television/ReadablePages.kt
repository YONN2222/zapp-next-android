package com.yonn2222.zapp.ui.television

import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import com.yonn2222.zapp.ui.components.focusRing
import com.yonn2222.zapp.ui.theme.KinoShapes
import com.yonn2222.zapp.ui.theme.isTelevision
import kotlinx.coroutines.launch

private const val STEP = 0.6f

/** For a text that is longer than the page: the arrows of a remote control go through it. */
@Composable
fun Modifier.scrollsWithKeys(list: LazyListState): Modifier {
	if (!isTelevision()) return this
	val scope = rememberCoroutineScope()

	return this
		.onKeyEvent { event ->
			val isDown = event.key == Key.DirectionDown
			val canScroll = if (isDown) list.canScrollForward else event.key == Key.DirectionUp && list.canScrollBackward
			if (!canScroll || event.type != KeyEventType.KeyDown) return@onKeyEvent false

			val step = list.layoutInfo.viewportSize.height * STEP
			scope.launch { list.animateScrollBy(if (isDown) step else -step) }
			true
		}
		.remembersFocus()
		.focusable()
}

/** For something that is only read: a page scrolls to what has the focus, so it has to get it. */
@Composable
fun Modifier.focusStop(): Modifier {
	if (!isTelevision()) return this
	val interactionSource = remember { MutableInteractionSource() }
	val isFocused by interactionSource.collectIsFocusedAsState()

	return this
		.then(if (isFocused) Modifier.focusRing(KinoShapes.Cover) else Modifier)
		.remembersFocus()
		.focusable(interactionSource = interactionSource)
}

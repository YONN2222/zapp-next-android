package com.yonn2222.zapp.ui.television

import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import kotlin.time.Duration.Companion.milliseconds
import kotlinx.coroutines.delay

private val MARGIN = 48.dp
private val MARGIN_BESIDE_RAIL = 84.dp

private val PAUSE = 50.milliseconds

/** How often a page that comes back is asked for the card that had the focus. */
private const val RETURN_ATTEMPTS = 10

/** How often a new page is asked for what it begins with. */
private const val START_ATTEMPTS = 20

/** For [com.yonn2222.zapp.ui.theme.KinoSpacing.PageMargin]. */
val LocalTelevisionMargin = compositionLocalOf { MARGIN }

/**
 * Around every page on televisions. Something always has the focus: when the page opens, when it
 * comes back and when the card with the focus is gone.
 */
@Composable
fun TelevisionPage(route: String?, content: @Composable () -> Unit) {
	val frame = LocalRail.current!!
	val rail = frame.takeIf { it.pageOf(route) != null }
	val lifecycle = LocalLifecycleOwner.current.lifecycle
	val memory = rememberFocusMemory()
	val waitingArea = remember { FocusRequester() }
	val pageArea = remember { FocusRequester() }
	var hasFocus by remember { mutableStateOf(false) }
	var isWaiting by remember { mutableStateOf(false) }

	LaunchedEffect(Unit) { waitingArea.requestFocus() }
	LaunchedEffect(hasFocus, frame.isOpen) {
		// a page that is about to disappear must not take it back
		val isVisible = lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)
		if (!hasFocus && !frame.isOpen && isVisible) waitingArea.requestFocus()
	}
	LaunchedEffect(isWaiting) {
		if (isWaiting) giveFocusToPage(memory, pageArea)
	}

	Box(
		Modifier
			.fillMaxSize()
			.onFocusChanged { hasFocus = it.hasFocus }
	) {
		// has the focus as long as the page has nothing for it
		Spacer(
			Modifier
				.matchParentSize()
				.padding(start = MARGIN_BESIDE_RAIL)
				.focusRequester(waitingArea)
				.focusRequester(frame.page)
				.onFocusChanged { isWaiting = it.isFocused }
				.focusable()
				.clearAndSetSemantics {}
		)
		Box(
			Modifier
				.focusRequester(pageArea)
				.focusGroup()
		) {
			CompositionLocalProvider(
				LocalRail provides rail,
				LocalFocusMemory provides memory,
				LocalTelevisionMargin provides if (rail == null) MARGIN else MARGIN_BESIDE_RAIL,
				content = content
			)
		}
	}
}

private suspend fun giveFocusToPage(memory: FocusMemory, pageArea: FocusRequester) {
	if (memory.hasLast) {
		repeat(RETURN_ATTEMPTS) {
			if (memory.focusLast()) return
			delay(PAUSE)
		}
	}
	// nothing is there before the page has loaded something
	var attempts = 0
	while (!memory.focusLastRow() && memory.start?.requestFocus() != true) {
		// a page that stays empty still has its buttons
		if (!memory.isEmpty && ++attempts > START_ATTEMPTS && pageArea.requestFocus()) return
		delay(PAUSE)
	}
}

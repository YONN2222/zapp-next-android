package com.yonn2222.zapp.ui.television

import androidx.compose.foundation.focusGroup
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.currentCompositeKeyHashCode
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.positionInRoot
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.yonn2222.zapp.ui.theme.isTelevision

/** Something that can have the focus. */
class FocusEntry {
	val requester = FocusRequester()
	var place: LayoutCoordinates? = null

	val left: Float
		get() = place?.takeIf { it.isAttached }?.positionInRoot()?.x ?: Float.MAX_VALUE
}

/**
 * Knows everything that can have the focus in a page or in one of its rows, and what had it last.
 *
 * @param page only for the memory of a row, the page remembers the same entry
 * @param lastFocused stays when the page is left and opened again
 * @param isVisible false while the page disappears, then its focus jumps around
 */
class FocusMemory(
	private val page: FocusMemory?,
	private val lastFocused: MutableState<Long?>,
	private val isVisible: () -> Boolean
) {
	private val entries = LinkedHashMap<Long, FocusEntry>()
	private var lastRow: FocusMemory? = null

	/** What a page begins with, see [startsFocus]. */
	var start: FocusRequester? = null

	val hasLast: Boolean
		get() = lastFocused.value != null

	val isEmpty: Boolean
		get() = entries.isEmpty()

	fun add(id: Long, entry: FocusEntry) {
		entries[id] = entry
		page?.add(id, entry)
	}

	fun remove(id: Long, entry: FocusEntry) {
		// a new card can already have taken its place
		if (entries[id] === entry) entries.remove(id)
		page?.remove(id, entry)
	}

	fun keep(id: Long) {
		if (!isVisible()) return

		lastFocused.value = id
		page?.keep(id)
		page?.lastRow = this
	}

	/** @return false if the entry is not there */
	fun focusLast(): Boolean = entries[lastFocused.value]?.requester?.requestFocus() ?: false

	/** The first one of a row that is not disabled, they do not arrive in their order. */
	fun focusFirst(): Boolean = entries.values.sortedBy { it.left }.any { it.requester.requestFocus() }

	/** For a card that is gone. */
	fun focusLastRow(): Boolean = lastRow?.focusFirst() ?: false
}

/** Null on phones and tablets and in panels, which have a window of their own. */
val LocalFocusMemory = compositionLocalOf<FocusMemory?> { null }

@Composable
fun rememberFocusMemory(page: FocusMemory? = null): FocusMemory {
	val lastFocused = rememberSaveable { mutableStateOf<Long?>(null) }
	val lifecycle = LocalLifecycleOwner.current.lifecycle

	return remember(page, lifecycle) {
		FocusMemory(page, lastFocused, isVisible = { lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED) })
	}
}

/** For everything that can have the focus. */
@Composable
fun Modifier.remembersFocus(): Modifier {
	val memory = LocalFocusMemory.current ?: return this
	// the same when the page is opened again, contains the keys of lists
	val id = currentCompositeKeyHashCode
	val entry = remember { FocusEntry() }

	DisposableEffect(memory, id) {
		memory.add(id, entry)
		onDispose { memory.remove(id, entry) }
	}

	return this
		.onPlaced { entry.place = it }
		.focusRequester(entry.requester)
		.onFocusChanged { if (it.isFocused) memory.keep(id) }
}

/** For the part of a page that is the first to get the focus. */
@Composable
fun Modifier.startsFocus(): Modifier {
	val memory = LocalFocusMemory.current ?: return this
	val focusRequester = remember { FocusRequester() }

	DisposableEffect(memory) {
		memory.start = focusRequester
		onDispose { if (memory.start === focusRequester) memory.start = null }
	}

	return focusRequester(focusRequester)
}

/** For a line of a grid: otherwise the way to the right leads from its last card into a longer line. */
@Composable
fun Modifier.staysInLine(): Modifier {
	if (!isTelevision()) return this

	return this
		.focusProperties {
			onExit = { if (requestedFocusDirection == FocusDirection.Right) cancelFocusChange() }
		}
		.focusGroup()
}

/** Around a line of cards or buttons: the focus comes back to the last one of them and never jumps into another line. */
@Composable
fun FocusRow(content: @Composable (Modifier) -> Unit) {
	val page = LocalFocusMemory.current
	if (page == null) {
		content(Modifier)
		return
	}

	val memory = rememberFocusMemory(page)
	val rail = LocalRail.current

	val modifier = Modifier.focusProperties {
		onEnter = { if (!memory.focusLast()) memory.focusFirst() }
		onExit = {
			when (requestedFocusDirection) {
				FocusDirection.Left -> if (rail != null) rail.open() else cancelFocusChange()
				FocusDirection.Right -> cancelFocusChange()
			}
		}
	}

	CompositionLocalProvider(LocalFocusMemory provides memory) { content(modifier) }
}

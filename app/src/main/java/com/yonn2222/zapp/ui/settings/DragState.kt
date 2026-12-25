package com.yonn2222.zapp.ui.settings

import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.lazy.LazyListItemInfo
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos

private const val SCROLL_PIXELS_PER_FRAME = 16f

/** Lets the user drag entries of a list, which scrolls along at its edges. */
@Stable
class DragState(private val listState: LazyListState, private val onMove: (key: String, targetKey: String) -> Unit) {

	var draggedKey by mutableStateOf<String?>(null)
		private set

	private var startPosition = 0
	private var draggedPixels by mutableFloatStateOf(0f)

	/** Place the entry has just left, until the list shows it at the new one. */
	private var leftIndex = -1

	private val draggedItem: LazyListItemInfo?
		get() = listState.layoutInfo.visibleItemsInfo.find { it.key == draggedKey }

	/** How far the finger has moved the entry away from its place in the list. */
	val offset: Float
		get() = draggedItem?.let { startPosition + draggedPixels - it.offset } ?: 0f

	fun start(key: String) {
		draggedKey = key
		startPosition = draggedItem?.offset ?: 0
		draggedPixels = 0f
		leftIndex = -1
	}

	fun drag(pixels: Float) {
		draggedPixels += pixels
	}

	fun stop() {
		draggedKey = null
	}

	/** Call this for every frame while an entry is dragged. */
	suspend fun update(keys: List<String>) {
		val item = draggedItem ?: return
		val top = item.offset + offset
		val bottom = top + item.size
		val end = listState.layoutInfo.run { viewportEndOffset - afterContentPadding }


		if (item.index != leftIndex) {
			moveToTarget(item, middle = (top + bottom) / 2, keys)
		}

		if (top < 0) {
			listState.scrollBy(-SCROLL_PIXELS_PER_FRAME)
		} else if (bottom > end) {
			listState.scrollBy(SCROLL_PIXELS_PER_FRAME)
		}
	}

	/**
	 * Otherwise the list would scroll along with its first entry when that one is moved. Has to run
	 * before the list is measured with the new order.
	 */
	fun keepScrollPosition() {
		listState.requestScrollToItem(listState.firstVisibleItemIndex, listState.firstVisibleItemScrollOffset)
	}

	private fun moveToTarget(item: LazyListItemInfo, middle: Float, keys: List<String>) {
		val target = listState.layoutInfo.visibleItemsInfo.find {
			it.key in keys && it.key != item.key && middle.toInt() in it.offset..it.offset + it.size
		} ?: return


		leftIndex = item.index
		onMove(item.key as String, target.key as String)
	}
}

/** @param keys of all entries that can be dragged, the list can also contain other items */
@Composable
fun rememberDragState(
	listState: LazyListState,
	keys: List<String>,
	onMove: (key: String, targetKey: String) -> Unit
): DragState {
	val currentKeys by rememberUpdatedState(keys)
	val currentOnMove by rememberUpdatedState(onMove)
	val dragState = remember(listState) { DragState(listState) { key, target -> currentOnMove(key, target) } }

	LaunchedEffect(dragState.draggedKey) {
		while (dragState.draggedKey != null) {
			withFrameNanos { dragState.keepScrollPosition() }
			dragState.update(currentKeys)
		}
	}

	return dragState
}

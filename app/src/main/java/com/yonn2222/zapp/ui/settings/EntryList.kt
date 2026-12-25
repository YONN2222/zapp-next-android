package com.yonn2222.zapp.ui.settings

import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.yonn2222.zapp.data.settings.EntryOrder
import com.yonn2222.zapp.data.settings.Setting
import com.yonn2222.zapp.ui.theme.KinoSpacing

/** What [entryList] needs, has to be created outside of the list. */
@Stable
class EntryListState(
	val entries: List<Entry>,
	val order: EntryOrder,
	val dragState: DragState,
	val setting: Setting<EntryOrder>,
	private val alwaysVisibleKey: String?,
	private val minVisible: Int,
	private val isPart: (String) -> Boolean
) {
	val defaults = entries.map { it.key }

	/** The keys of this list. */
	val keys: List<String>
		get() = order.allKeys(defaults).filter(isPart)

	fun moveBy(key: String, distance: Int) {
		val target = keys.getOrNull(keys.indexOf(key) + distance) ?: return
		setting.set(order.move(key, target, defaults))
	}

	/** The order is stored too, so a list with nothing hidden is not taken for one nobody has arranged. */
	fun toggle(key: String) = setting.set(order.copy(keys = order.allKeys(defaults)).toggle(key))

	fun canToggle(key: String): Boolean = key != alwaysVisibleKey && order.canToggle(key, defaults, minVisible)
}

/**
 * @param entries in the default order
 * @param minVisible so many entries can not be hidden
 */
@Composable
fun rememberEntryListState(
	entries: List<Entry>,
	setting: Setting<EntryOrder>,
	listState: LazyListState,
	alwaysVisibleKey: String? = null,
	minVisible: Int = 0,
	/** What applies, if that is not what is stored. */
	shownAs: (EntryOrder) -> EntryOrder = { it },
	/** The entries of this list, if the others are in another one. */
	isPart: (String) -> Boolean = { true }
): EntryListState {
	val stored by setting.value.collectAsState()
	val defaults = entries.map { it.key }
	val dragState = rememberDragState(listState, defaults) { key, targetKey ->
		setting.set(shownAs(setting.value.value).move(key, targetKey, defaults))
	}

	return EntryListState(entries, shownAs(stored), dragState, setting, alwaysVisibleKey, minVisible, isPart)
}

/** Entries the user can arrange and hide, every change is saved at once. */
fun LazyListScope.entryList(state: EntryListState) {
	val entriesByKey = state.entries.associateBy { it.key }

	items(state.keys, key = { it }) { key ->
		val isDragged = key == state.dragState.draggedKey

		EntryRow(
			entry = entriesByKey.getValue(key),
			isHidden = key in state.order.hiddenKeys,
			canToggle = state.canToggle(key),
			dragState = state.dragState,
			onMoveBy = { state.moveBy(key, it) },
			onToggleClick = { state.toggle(key) },
			modifier = Modifier
				.then(
					if (isDragged) {
						Modifier
							.zIndex(1f)
							.graphicsLayer { translationY = state.dragState.offset }
					} else {
						Modifier.animateItem(fadeInSpec = null, fadeOutSpec = null)
					}
				)
				.padding(horizontal = KinoSpacing.PageMargin)
				.padding(top = 8.dp)
		)
	}
}

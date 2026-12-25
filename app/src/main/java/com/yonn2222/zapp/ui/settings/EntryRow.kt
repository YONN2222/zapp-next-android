package com.yonn2222.zapp.ui.settings

import androidx.activity.compose.BackHandler
import androidx.annotation.DrawableRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.yonn2222.zapp.R
import com.yonn2222.zapp.ui.components.clearGlass
import com.yonn2222.zapp.ui.components.focusRing
import com.yonn2222.zapp.ui.components.kinoClickable
import com.yonn2222.zapp.ui.television.settingWidth
import com.yonn2222.zapp.ui.theme.KinoColors
import com.yonn2222.zapp.ui.theme.KinoShapes
import com.yonn2222.zapp.ui.theme.KinoType
import kotlinx.coroutines.launch

/** Something the user can arrange and hide. */
data class Entry(val key: String, val title: String, @DrawableRes val logo: Int? = null)

/**
 * Entry of an [entryList]. Can be moved with its handle, with actions for screen readers and with
 * a remote control: OK picks it up, the arrows move it, OK or back puts it down.
 */
@Composable
fun EntryRow(
	entry: Entry,
	isHidden: Boolean,
	canToggle: Boolean,
	dragState: DragState,
	onMoveBy: (distance: Int) -> Unit,
	onToggleClick: () -> Unit,
	modifier: Modifier = Modifier
) {
	val interactionSource = remember { MutableInteractionSource() }
	val isFocused by interactionSource.collectIsFocusedAsState()
	var isPickedUp by remember { mutableStateOf(false) }
	val bringIntoViewRequester = remember { BringIntoViewRequester() }
	val scope = rememberCoroutineScope()
	val moveUp = stringResource(R.string.move_up)
	val moveDown = stringResource(R.string.move_down)

	BackHandler(enabled = isPickedUp) { isPickedUp = false }

	Row(
		modifier = modifier
			.settingWidth()
			.fillMaxWidth()
			.height(56.dp)
			.bringIntoViewRequester(bringIntoViewRequester)
			.then(if (isFocused) Modifier.focusRing(KinoShapes.Panel) else Modifier)
			.onKeyEvent { event ->
				val moves = event.arrowDistance()

				when {
					event.isConfirm() -> {
						if (event.type == KeyEventType.KeyUp) isPickedUp = !isPickedUp
						true
					}
					isPickedUp && moves != null -> {
						if (event.type == KeyEventType.KeyDown) {
							onMoveBy(moves)
							scope.launch {
								// it has its new place in the next frame
								withFrameNanos {}
								bringIntoViewRequester.bringIntoView()
							}
						}
						true
					}
					else -> false
				}
			}
			.focusable(interactionSource = interactionSource)
			.semantics(mergeDescendants = true) {
				customActions = listOf(
					CustomAccessibilityAction(moveUp) { onMoveBy(-1); true },
					CustomAccessibilityAction(moveDown) { onMoveBy(1); true }
				)
			}
			.clearGlass(KinoShapes.Panel)
			.then(if (isPickedUp) Modifier.background(KinoColors.SelectedChoice, KinoShapes.Panel) else Modifier)
			.padding(start = 18.dp, end = 4.dp),
		verticalAlignment = Alignment.CenterVertically
	) {
		Row(
			modifier = Modifier
				.weight(1f)
				.alpha(if (isHidden) 0.45f else 1f),
			horizontalArrangement = Arrangement.spacedBy(14.dp),
			verticalAlignment = Alignment.CenterVertically
		) {
			entry.logo?.let { Image(painterResource(it), null, Modifier.size(width = 44.dp, height = 24.dp)) }
			Text(entry.title, style = KinoType.Button, maxLines = 1, overflow = TextOverflow.Ellipsis)
		}

		if (canToggle) {
			VisibilityButton(entry.title, isHidden, onToggleClick)
		}
		DragHandle(entry.key, dragState)
	}
}

@Composable
private fun VisibilityButton(title: String, isHidden: Boolean, onClick: () -> Unit) {
	Box(
		modifier = Modifier
			.size(48.dp)
			.kinoClickable(KinoShapes.Capsule, onClick = onClick),
		contentAlignment = Alignment.Center
	) {
		Icon(
			painter = painterResource(if (isHidden) R.drawable.lucide_eye_off else R.drawable.lucide_eye),
			contentDescription = stringResource(if (isHidden) R.string.show_entry else R.string.hide_entry, title),
			modifier = Modifier.size(22.dp)
		)
	}
}

/** Only for fingers, all others move the row itself. */
@Composable
private fun DragHandle(key: String, dragState: DragState) {
	Box(
		modifier = Modifier
			.width(44.dp)
			.height(56.dp)
			.pointerInput(key) {
				detectDragGestures(
					onDragStart = { dragState.start(key) },
					onDragEnd = dragState::stop,
					onDragCancel = dragState::stop
				) { change, distance ->
					change.consume()
					dragState.drag(distance.y)
				}
			},
		contentAlignment = Alignment.Center
	) {
		Icon(
			painter = painterResource(R.drawable.lucide_grip_vertical),
			contentDescription = null,
			modifier = Modifier.size(20.dp),
			tint = KinoColors.TextSecondary
		)
	}
}

private fun KeyEvent.isConfirm() = key == Key.DirectionCenter || key == Key.Enter

private fun KeyEvent.arrowDistance(): Int? = when (key) {
	Key.DirectionUp -> -1
	Key.DirectionDown -> 1
	else -> null
}

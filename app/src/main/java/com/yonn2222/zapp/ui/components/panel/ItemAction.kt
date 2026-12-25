package com.yonn2222.zapp.ui.components.panel

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics

/** Something to do with a card, offered in a [GlassPanel] and directly by the screen reader. */
data class ItemAction(
	@StringRes val text: Int,
	@DrawableRes val icon: Int,
	val isDestructive: Boolean = false,
	val onClick: () -> Unit
)

/** @param onDone closes the panel */
@Composable
fun PanelActions(actions: List<ItemAction>, onDone: () -> Unit) {
	actions.forEach { action ->
		PanelAction(
			text = stringResource(action.text),
			icon = action.icon,
			onClick = {
				onDone()
				action.onClick()
			},
			isDestructive = action.isDestructive
		)
	}
}

@Composable
fun Modifier.accessibilityActions(actions: List<ItemAction>): Modifier {
	val resources = LocalResources.current

	return semantics {
		customActions = actions.map { action ->
			CustomAccessibilityAction(resources.getString(action.text)) {
				action.onClick()
				true
			}
		}
	}
}

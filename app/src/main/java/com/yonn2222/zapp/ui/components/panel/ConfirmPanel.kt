package com.yonn2222.zapp.ui.components.panel

import androidx.annotation.DrawableRes
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.yonn2222.zapp.R

/**
 * Asks before something is lost.
 *
 * @param action title of the panel and of its red button
 */
@Composable
fun ConfirmPanel(
	action: String,
	@DrawableRes icon: Int,
	question: String,
	onConfirm: () -> Unit,
	onDismiss: () -> Unit
) {
	GlassPanel(action, onDismiss) {
		PanelText(question, Modifier.padding(bottom = 8.dp))
		PanelAction(
			text = action,
			icon = icon,
			onClick = {
				onDismiss()
				onConfirm()
			},
			isDestructive = true
		)
		PanelAction(stringResource(R.string.cancel), R.drawable.lucide_x, onClick = onDismiss)
	}
}

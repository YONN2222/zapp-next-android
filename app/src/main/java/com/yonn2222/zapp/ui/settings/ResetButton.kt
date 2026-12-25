package com.yonn2222.zapp.ui.settings

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.yonn2222.zapp.R
import com.yonn2222.zapp.ui.components.GlassButton
import com.yonn2222.zapp.ui.components.panel.ConfirmPanel
import com.yonn2222.zapp.ui.television.settingWidth
import com.yonn2222.zapp.ui.theme.KinoSpacing

/** End of every page with settings, asks before it resets something. */
@Composable
fun ResetButton(question: String, onReset: () -> Unit) {
	var isOpen by rememberSaveable { mutableStateOf(false) }

	GlassButton(
		text = stringResource(R.string.reset),
		icon = R.drawable.lucide_rotate_ccw,
		onClick = { isOpen = true },
		modifier = Modifier
			.padding(horizontal = KinoSpacing.PageMargin)
			.padding(top = 24.dp)
			.settingWidth()
			.fillMaxWidth()
	)

	if (isOpen) {
		ConfirmPanel(
			action = stringResource(R.string.reset),
			icon = R.drawable.lucide_rotate_ccw,
			question = question,
			onConfirm = onReset,
			onDismiss = { isOpen = false }
		)
	}
}

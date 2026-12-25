package com.yonn2222.zapp.ui.components.panel

import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.yonn2222.zapp.R
import com.yonn2222.zapp.ui.components.kinoClickable
import com.yonn2222.zapp.ui.theme.KinoColors
import com.yonn2222.zapp.ui.theme.KinoShapes
import com.yonn2222.zapp.ui.theme.KinoType
import com.yonn2222.zapp.ui.theme.cardMetaStyle

/**
 * One of several options in a [GlassPanel]. The first selected one is scrolled into view and gets
 * the focus when the panel opens.
 */
@Composable
fun PanelChoice(
	text: String,
	isSelected: Boolean,
	onClick: () -> Unit,
	detail: String? = null,
	/** A checkbox if several can be chosen. */
	role: Role = Role.RadioButton
) {
	val bringIntoViewRequester = remember { BringIntoViewRequester() }
	val focusRequester = remember { FocusRequester() }
	val panelFocus = LocalPanelFocus.current

	LaunchedEffect(Unit) {
		if (isSelected && !panelFocus.isTaken) {
			panelFocus.isTaken = true
			bringIntoViewRequester.bringIntoView()
			focusRequester.requestFocus()
		}
	}

	Row(
		modifier = Modifier
			.fillMaxWidth()
			.bringIntoViewRequester(bringIntoViewRequester)
			.focusRequester(focusRequester)
			.kinoClickable(KinoShapes.Panel, role, onClick = onClick)
			.semantics { selected = isSelected }
			.background(if (isSelected) KinoColors.SelectedChoice else Color.Transparent, KinoShapes.Panel)
			.heightIn(min = 48.dp)
			.padding(horizontal = 16.dp, vertical = 6.dp),
		horizontalArrangement = Arrangement.spacedBy(12.dp),
		verticalAlignment = Alignment.CenterVertically
	) {
		Column(Modifier.weight(1f)) {
			Text(text, style = KinoType.Button)
			detail?.let { Text(it, color = KinoColors.TextSecondary, style = cardMetaStyle) }
		}

		if (isSelected) {
			Icon(painterResource(R.drawable.lucide_check), null, Modifier.size(20.dp))
		}
	}
}

/** Something to do in a [GlassPanel]. */
@Composable
fun PanelAction(
	text: String,
	@DrawableRes icon: Int,
	onClick: () -> Unit,
	isDestructive: Boolean = false
) {
	val color = if (isDestructive) KinoColors.Signal else KinoColors.Text

	Row(
		modifier = Modifier
			.fillMaxWidth()
			.kinoClickable(KinoShapes.Panel, onClick = onClick)
			.heightIn(min = 48.dp)
			.padding(horizontal = 16.dp, vertical = 6.dp),
		horizontalArrangement = Arrangement.spacedBy(12.dp),
		verticalAlignment = Alignment.CenterVertically
	) {
		Icon(painterResource(icon), null, Modifier.size(20.dp), tint = color)
		Text(text, color = color, style = KinoType.Button)
	}
}

/** Explanation in a [GlassPanel]. */
@Composable
fun PanelText(text: String, modifier: Modifier = Modifier) {
	Text(
		text = text,
		modifier = modifier
			.readableWithKeys()
			.padding(horizontal = 12.dp),
		color = KinoColors.TextSecondary,
		style = KinoType.Body
	)
}

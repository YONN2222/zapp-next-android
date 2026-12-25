package com.yonn2222.zapp.ui.settings

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.yonn2222.zapp.R
import com.yonn2222.zapp.data.settings.Setting
import com.yonn2222.zapp.ui.components.clearGlass
import com.yonn2222.zapp.ui.components.glassEdge
import com.yonn2222.zapp.ui.components.kinoClickable
import com.yonn2222.zapp.ui.components.panel.GlassPanel
import com.yonn2222.zapp.ui.components.panel.PanelChoice
import com.yonn2222.zapp.ui.television.settingWidth
import com.yonn2222.zapp.ui.theme.KinoColors
import com.yonn2222.zapp.ui.theme.KinoShapes
import com.yonn2222.zapp.ui.theme.KinoSpacing
import com.yonn2222.zapp.ui.theme.KinoType

@Composable
fun SettingsHeading(text: String) {
	Text(
		text = text,
		modifier = Modifier
			.padding(horizontal = KinoSpacing.PageMargin)
			.padding(top = KinoSpacing.AboveRow, bottom = 12.dp)
			.semantics { heading() },
		style = KinoType.RowTitle
	)
}

/** Row of a page with settings, opens something or does something. */
@Composable
fun SettingRow(
	title: String,
	onClick: () -> Unit,
	modifier: Modifier = Modifier,
	detail: String? = null,
	role: Role = Role.Button,
	isEnabled: Boolean = true,
	start: @Composable () -> Unit = {},
	end: @Composable () -> Unit = { RowChevron() }
) {
	Row(
		modifier = Modifier
			.padding(horizontal = KinoSpacing.PageMargin)
			.padding(top = 8.dp)
			.settingWidth()
			.fillMaxWidth()
			.kinoClickable(KinoShapes.Panel, role, isEnabled, onClick = onClick)
			.then(modifier)
			.clearGlass(KinoShapes.Panel)
			.heightIn(min = 56.dp)
			.padding(horizontal = 18.dp, vertical = 8.dp),
		horizontalArrangement = Arrangement.spacedBy(16.dp),
		verticalAlignment = Alignment.CenterVertically
	) {
		start()
		Column(Modifier.weight(1f)) {
			Text(title, style = KinoType.Button)
			detail?.let { Text(it, color = KinoColors.TextSecondary, style = KinoType.Meta) }
		}
		end()
	}
}

@Composable
private fun RowChevron() {
	Icon(
		painter = painterResource(R.drawable.lucide_chevron_right),
		contentDescription = null,
		modifier = Modifier.size(20.dp),
		tint = KinoColors.TextSecondary
	)
}

/** Setting that is on or off. */
@Composable
fun SwitchRow(title: String, setting: Setting<Boolean>, detail: String? = null) {
	val isOn by setting.value.collectAsState()
	SwitchRow(title, isOn, onClick = { setting.set(!isOn) }, detail = detail)
}

/** @param beforeSwitch another button for the same row */
@Composable
fun SwitchRow(
	title: String,
	isOn: Boolean,
	onClick: () -> Unit,
	detail: String? = null,
	isEnabled: Boolean = true,
	start: @Composable () -> Unit = {},
	beforeSwitch: @Composable () -> Unit = {}
) {
	SettingRow(
		title = title,
		onClick = onClick,
		modifier = Modifier.semantics { toggleableState = if (isOn) ToggleableState.On else ToggleableState.Off },
		detail = detail,
		role = Role.Switch,
		isEnabled = isEnabled,
		start = start,
		end = {
			beforeSwitch()
			GlassSwitch(isOn)
		}
	)
}

/** Setting with several values, shows the current one and opens a panel with all of them. */
@Composable
fun <T> ChoiceRow(title: String, setting: Setting<T>, choices: List<T>, label: @Composable (T) -> String) {
	val selected by setting.value.collectAsState()
	var isOpen by rememberSaveable { mutableStateOf(false) }

	SettingRow(title, onClick = { isOpen = true }, detail = label(selected))

	if (isOpen) {
		GlassPanel(title, onDismiss = { isOpen = false }) {
			choices.forEach { choice ->
				PanelChoice(
					text = label(choice),
					isSelected = choice == selected,
					onClick = {
						isOpen = false
						setting.set(choice)
					}
				)
			}
		}
	}
}

/** Only shows the state, the row around it is what the user taps. */
@Composable
private fun GlassSwitch(isOn: Boolean) {
	val knobPosition by animateDpAsState(if (isOn) 23.dp else 3.dp, tween(120))

	Box(
		Modifier
			.size(width = 50.dp, height = 30.dp)
			.background(if (isOn) Color.White else Color.White.copy(alpha = 0.12f), KinoShapes.Capsule)
			.glassEdge(KinoShapes.Capsule),
		contentAlignment = Alignment.CenterStart
	) {
		Box(
			Modifier
				.offset { IntOffset(knobPosition.roundToPx(), 0) }
				.size(24.dp)
				.background(if (isOn) Color.Black else Color.White, CircleShape)
		)
	}
}

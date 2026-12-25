package com.yonn2222.zapp.ui.usage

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
import com.yonn2222.zapp.data.settings.AppSettings
import com.yonn2222.zapp.data.usage.UsageNumbers
import com.yonn2222.zapp.ui.components.GlassButton
import com.yonn2222.zapp.ui.components.panel.GlassPanel
import com.yonn2222.zapp.ui.components.panel.PanelAction
import com.yonn2222.zapp.ui.components.panel.PanelText
import com.yonn2222.zapp.ui.settings.SettingRow
import com.yonn2222.zapp.ui.settings.SwitchRow
import org.koin.compose.koinInject

/** Asks at the start of the app whether the usage may be counted. Both answers look the same. */
@Composable
fun UsageQuestion(usageNumbers: UsageNumbers = koinInject()) {
	var isOpen by rememberSaveable { mutableStateOf(usageNumbers.shouldAsk()) }
	var showsDetails by rememberSaveable { mutableStateOf(false) }

	if (!isOpen) {
		return
	}

	val answer = { isAllowed: Boolean ->
		isOpen = false
		usageNumbers.answerQuestion(isAllowed)
	}
	val close = {
		isOpen = false
		usageNumbers.closeQuestion()
	}

	GlassPanel(stringResource(R.string.usage_question), onDismiss = close) {
		PanelText(stringResource(R.string.usage_question_text))
		if (showsDetails) {
			UsageDetails()
		} else {
			PanelAction(stringResource(R.string.usage_details), R.drawable.lucide_info, onClick = { showsDetails = true })
		}
		GlassButton(
			text = stringResource(R.string.usage_allow),
			icon = null,
			onClick = { answer(true) },
			modifier = Modifier
				.fillMaxWidth()
				.padding(top = 8.dp)
		)
		GlassButton(
			text = stringResource(R.string.usage_refuse),
			icon = null,
			onClick = { answer(false) },
			modifier = Modifier
				.fillMaxWidth()
				.padding(top = 8.dp)
		)
	}
}

/** Changes the answer later. Shows nothing in builds that never send anything. */
@Composable
fun UsageRows(usageNumbers: UsageNumbers = koinInject(), settings: AppSettings = koinInject()) {
	var showsDetails by rememberSaveable { mutableStateOf(false) }

	if (!usageNumbers.isAvailable) {
		return
	}

	SwitchRow(stringResource(R.string.usage_numbers), settings.sendsUsageNumbers)
	SettingRow(stringResource(R.string.usage_details), onClick = { showsDetails = true })

	if (showsDetails) {
		GlassPanel(stringResource(R.string.usage_details), onDismiss = { showsDetails = false }) { UsageDetails() }
	}
}

@Composable
private fun UsageDetails() {
	listOf(R.string.usage_sent, R.string.usage_never_sent, R.string.usage_server).forEach {
		PanelText(stringResource(it), Modifier.padding(vertical = 4.dp))
	}
}

package com.yonn2222.zapp.ui.classic

import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.yonn2222.zapp.R
import com.yonn2222.zapp.data.settings.AppSettings
import com.yonn2222.zapp.data.settings.ClassicFact
import com.yonn2222.zapp.data.settings.ClassicLook
import com.yonn2222.zapp.data.settings.ClassicTap
import com.yonn2222.zapp.ui.components.HeaderPage
import com.yonn2222.zapp.ui.search.SearchOrderRow
import com.yonn2222.zapp.ui.search.StandardFilterRow
import com.yonn2222.zapp.ui.search.mediathekChannels
import com.yonn2222.zapp.ui.settings.ChoiceRow
import com.yonn2222.zapp.ui.settings.ResetButton
import com.yonn2222.zapp.ui.settings.SettingsHeading
import com.yonn2222.zapp.ui.settings.SwitchRow
import org.koin.compose.koinInject

@Composable
fun CustomizeClassicScreen(onBackClick: () -> Unit, settings: AppSettings = koinInject()) {
	HeaderPage(stringResource(R.string.customize_classic), onBackClick) {
		item {
			ChoiceRow(stringResource(R.string.row_look), settings.classicLook, ClassicLook.entries) {
				stringResource(lookText(it))
			}
			ChoiceRow(stringResource(R.string.tap_action), settings.classicTap, ClassicTap.entries) {
				stringResource(if (it == ClassicTap.Details) R.string.tap_details else R.string.tap_play)
			}
			SearchOrderRow(settings.classicOrder)
			StandardFilterRow(settings.classicFilter, mediathekChannels)

			SettingsHeading(stringResource(R.string.shown_facts))
			settings.classicFacts.forEach { (fact, setting) -> SwitchRow(stringResource(factText(fact)), setting) }

			ResetButton(stringResource(R.string.reset_classic_question)) { settings.resetClassicMode() }
		}
	}
}

@StringRes
private fun lookText(look: ClassicLook): Int = when (look) {
	ClassicLook.Compact -> R.string.look_compact
	ClassicLook.Normal -> R.string.look_normal
	ClassicLook.WithPicture -> R.string.look_with_picture
}

@StringRes
private fun factText(fact: ClassicFact): Int = when (fact) {
	ClassicFact.Channel -> R.string.fact_channel
	ClassicFact.Topic -> R.string.fact_topic
	ClassicFact.Date -> R.string.fact_date
	ClassicFact.Duration -> R.string.fact_duration
	ClassicFact.Description -> R.string.fact_description
}

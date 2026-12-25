package com.yonn2222.zapp.ui.settings

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.yonn2222.zapp.R
import com.yonn2222.zapp.data.settings.AppSettings
import com.yonn2222.zapp.data.settings.CardSize
import com.yonn2222.zapp.data.settings.GlassLook
import org.koin.compose.koinInject

@Composable
fun AppearanceSettingsScreen(onBackClick: () -> Unit, settings: AppSettings = koinInject()) {
	ResettablePage(
		title = R.string.appearance,
		onBackClick = onBackClick,
		onReset = {
			settings.cardSize.reset()
			settings.showsCardTitles.reset()
			settings.glassLook.reset()
		}
	) {
		item {
			ChoiceRow(stringResource(R.string.card_size), settings.cardSize, CardSize.entries) { size ->
				stringResource(
					when (size) {
						CardSize.Small -> R.string.size_small
						CardSize.Normal -> R.string.size_normal
						CardSize.Large -> R.string.size_large
					}
				)
			}
			SwitchRow(stringResource(R.string.card_titles), settings.showsCardTitles)
			ChoiceRow(stringResource(R.string.glass_look), settings.glassLook, GlassLook.entries) { look ->
				stringResource(
					when (look) {
						GlassLook.Clear -> R.string.glass_clear
						GlassLook.Normal -> R.string.glass_normal
						GlassLook.Solid -> R.string.glass_solid
					}
				)
			}
		}
	}
}

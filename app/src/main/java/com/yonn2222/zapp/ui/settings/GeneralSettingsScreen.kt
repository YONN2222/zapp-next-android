package com.yonn2222.zapp.ui.settings

import androidx.annotation.StringRes
import androidx.appcompat.app.AppCompatDelegate
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.core.os.LocaleListCompat
import com.yonn2222.zapp.R
import com.yonn2222.zapp.data.settings.AppSettings
import com.yonn2222.zapp.data.settings.Setting
import com.yonn2222.zapp.data.settings.StartPage
import com.yonn2222.zapp.ui.main.Destination
import com.yonn2222.zapp.ui.main.destinations
import com.yonn2222.zapp.ui.theme.isTelevision
import com.yonn2222.zapp.util.LanguageHelper
import org.koin.compose.koinInject

private const val MIN_DESTINATIONS = 2

@Composable
fun GeneralSettingsScreen(onBackClick: () -> Unit, settings: AppSettings = koinInject()) {
	val isClassic by settings.classicMode.value.collectAsState()
	val entries = destinations(isClassic).map { Entry(it.route, stringResource(it.label), it.icon) }
	val listState = rememberLazyListState()
	val isTelevision = isTelevision()
	val bottomBarState = rememberEntryListState(
		entries, settings.bottomBar, listState, alwaysVisibleKey = Destination.Home.route, minVisible = MIN_DESTINATIONS
	)

	ResettablePage(
		title = R.string.general,
		onBackClick = onBackClick,
		onReset = {
			settings.startPage.reset()
			settings.bottomBar.reset()
		},
		listState = listState
	) {
		item {
			if (!isClassic) {
				ChoiceRow(stringResource(R.string.start_page), settings.startPage, StartPage.entries) {
					stringResource(startPageTitle(it))
				}
			}
			LanguageRow()
			// the rail always has the same pages
			if (!isTelevision) SettingsHeading(stringResource(R.string.bottom_bar))
		}
		if (!isTelevision) entryList(bottomBarState)
	}
}

@StringRes
private fun startPageTitle(page: StartPage): Int = when (page) {
	StartPage.Home -> R.string.nav_home
	StartPage.Live -> R.string.nav_live
	StartPage.Search -> R.string.nav_search
	StartPage.MyList -> R.string.nav_my_list
	StartPage.LastOpened -> R.string.last_opened
}

/** The system stores the language of an app. */
@Composable
private fun LanguageRow() {
	val context = LocalContext.current
	val languages = remember(context) { LanguageHelper.getAvailableLanguages(context) }
	val setting = remember(context) {
		Setting(default = "de", load = { LanguageHelper.getCurrentLanguageTag(context) }) { language ->
			AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags(language))
		}
	}

	ChoiceRow(stringResource(R.string.app_language), setting, languages.keys.toList()) { languages[it] ?: it }
}

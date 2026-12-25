package com.yonn2222.zapp.ui.settings

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import com.yonn2222.zapp.BuildConfig
import com.yonn2222.zapp.R
import com.yonn2222.zapp.data.settings.AppSettings
import com.yonn2222.zapp.ui.components.GlassIconButton
import com.yonn2222.zapp.ui.components.HeaderPage
import com.yonn2222.zapp.ui.components.areNotificationsOn
import com.yonn2222.zapp.ui.television.startsFocus
import com.yonn2222.zapp.ui.theme.isTelevision
import com.yonn2222.zapp.ui.usage.UsageRows
import com.yonn2222.zapp.util.IntentHelper
import org.koin.compose.koinInject

enum class SettingsPage(val route: String, @StringRes val title: Int) {
	Profiles("profiles", R.string.profiles),
	Backup("backup", R.string.backup_and_sync),
	More("settings_more", R.string.settings_more),
	General("customize_general", R.string.general),
	Broadcasters("customize_broadcasters", R.string.broadcasters),
	Appearance("customize_appearance", R.string.appearance),
	Home("customize_home", R.string.nav_home),
	HomeRows("customize_home_rows", R.string.more_rows),
	Live("customize_live", R.string.nav_live),
	Search("customize_search", R.string.nav_search),
	Classic("customize_classic", R.string.classic_mode),
	Playback("customize_playback", R.string.playback),
	History("settings_history", R.string.history),
	Storage("storage", if (BuildConfig.DOWNLOADS_ENABLED) R.string.downloads else R.string.storage),

	About("about", R.string.about)
}

@Composable
fun SettingsScreen(
	onPageClick: (SettingsPage) -> Unit,
	onBackClick: () -> Unit,
	beginsWithClassicMode: Boolean,
	settings: AppSettings = koinInject()
) {
	HeaderPage(stringResource(R.string.settings), onBackClick) {
		item {
			PageRows(
				listOf(SettingsPage.Profiles, SettingsPage.Playback, SettingsPage.Appearance, SettingsPage.Storage, SettingsPage.Backup),
				onPageClick
			)
			Box(if (beginsWithClassicMode) Modifier.startsFocus() else Modifier) {
				SwitchRow(stringResource(R.string.classic_mode), settings.classicMode, stringResource(R.string.classic_mode_summary))
			}
			PageRows(listOf(SettingsPage.More, SettingsPage.About), onPageClick)
		}
	}
}

/** What few people need. */
@Composable
fun MoreSettingsScreen(onPageClick: (SettingsPage) -> Unit, onBackClick: () -> Unit, settings: AppSettings = koinInject()) {
	val isClassic by settings.classicMode.value.collectAsState()

	HeaderPage(stringResource(R.string.settings_more), onBackClick) {
		item {
			// the classic mode has no home, and its search is its list
			val customizing = if (isClassic) {
				listOf(SettingsPage.Live, SettingsPage.Classic, SettingsPage.Broadcasters)
			} else {
				listOf(SettingsPage.Home, SettingsPage.Live, SettingsPage.Search, SettingsPage.Broadcasters)
			}
			PageRows(customizing, onPageClick)
			NotificationsRow()
			PageRows(listOf(SettingsPage.History, SettingsPage.General), onPageClick)
			UsageRows()
		}
	}
}

@Composable
private fun PageRows(pages: List<SettingsPage>, onPageClick: (SettingsPage) -> Unit) {
	pages.forEach { page ->
		SettingRow(stringResource(page.title), onClick = { onPageClick(page) })
	}
}

/** Only the system can switch them on and off. */
@Composable
private fun NotificationsRow() {
	val context = LocalContext.current
	if (isTelevision()) return

	SettingRow(
		title = stringResource(R.string.notifications),
		onClick = { IntentHelper.openNotificationSettings(context) },
		detail = if (areNotificationsOn()) null else stringResource(R.string.notifications_off)
	)
}

/** Page with settings and a button that resets all of them. */
@Composable
fun ResettablePage(
	@StringRes title: Int,
	onBackClick: () -> Unit,
	onReset: () -> Unit,
	listState: LazyListState = rememberLazyListState(),
	content: LazyListScope.() -> Unit
) {
	HeaderPage(stringResource(title), onBackClick, listState = listState) {
		content()
		item { ResetButton(stringResource(R.string.reset_page_question), onReset) }
	}
}

/** For the header of a main page. */
@Composable
fun SettingsButton(onClick: () -> Unit, modifier: Modifier = Modifier) {
	GlassIconButton(R.drawable.lucide_settings, stringResource(R.string.settings), onClick, modifier)
}

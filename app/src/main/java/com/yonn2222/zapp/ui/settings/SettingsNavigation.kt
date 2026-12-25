package com.yonn2222.zapp.ui.settings

import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavHostController
import com.yonn2222.zapp.R
import com.yonn2222.zapp.ui.backup.BackupScreen
import com.yonn2222.zapp.ui.main.page
import com.yonn2222.zapp.ui.profiles.ProfilesScreen

const val SETTINGS_ROUTE = "settings"

/** Set for the page that opens anew because its switch was used, a remote control stays there. */
const val BEGINS_WITH_CLASSIC_MODE = "begins_with_classic_mode"
private const val CHANNELS_ROUTE = "customize_channels"
private const val CHANGES_ROUTE = "about_changes"
private const val QUESTIONS_ROUTE = "about_questions"
private const val LICENCES_ROUTE = "about_licences"

/** All pages with settings. Those for search and classic mode belong to these screens. */
fun NavGraphBuilder.settingsPages(navController: NavHostController) {
	val goBack: () -> Unit = { navController.popBackStack() }

	page(SETTINGS_ROUTE) { entry ->
		SettingsScreen(
			onPageClick = { navController.navigate(it.route) },
			onBackClick = goBack,
			beginsWithClassicMode = entry.savedStateHandle.contains(BEGINS_WITH_CLASSIC_MODE)
		)
	}
	page(SettingsPage.Profiles.route) { ProfilesScreen(goBack) }
	page(SettingsPage.More.route) { MoreSettingsScreen({ navController.navigate(it.route) }, goBack) }

	page(SettingsPage.Backup.route) { BackupScreen(goBack) }
	page(SettingsPage.General.route) { GeneralSettingsScreen(goBack) }
	page(SettingsPage.Broadcasters.route) { BroadcastersScreen(goBack) }
	page(SettingsPage.Appearance.route) { AppearanceSettingsScreen(goBack) }
	page(SettingsPage.Home.route) {
		CustomizeHomeScreen({ navController.navigate(SettingsPage.HomeRows.route) }, goBack)
	}
	page(SettingsPage.HomeRows.route) { MoreHomeRowsScreen(goBack) }
	page(SettingsPage.Live.route) { LiveSettingsScreen({ navController.navigate(CHANNELS_ROUTE) }, goBack) }
	page(CHANNELS_ROUTE) { CustomizeChannelsScreen(goBack) }
	page(SettingsPage.Playback.route) { PlaybackSettingsScreen(goBack) }
	page(SettingsPage.History.route) { HistorySettingsScreen(goBack) }
	page(SettingsPage.Storage.route) { StorageScreen(goBack) }
	page(SettingsPage.About.route) {
		AboutScreen(
			onChangesClick = { navController.navigate(CHANGES_ROUTE) },
			onQuestionsClick = { navController.navigate(QUESTIONS_ROUTE) },
			onLicencesClick = { navController.navigate(LICENCES_ROUTE) },
			onBackClick = goBack
		)
	}
	page(CHANGES_ROUTE) { MarkdownScreen(R.string.about_changes, R.raw.changelog, goBack) }
	page(QUESTIONS_ROUTE) { MarkdownScreen(R.string.about_questions, R.raw.faq, goBack) }
	page(LICENCES_ROUTE) { LicencesScreen(goBack) }
}

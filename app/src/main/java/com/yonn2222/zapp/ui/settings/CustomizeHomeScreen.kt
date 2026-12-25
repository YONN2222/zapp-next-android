package com.yonn2222.zapp.ui.settings

import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.res.stringResource
import com.yonn2222.zapp.R
import com.yonn2222.zapp.data.catalog.HomeFilter
import com.yonn2222.zapp.data.catalog.RowGroups
import com.yonn2222.zapp.data.settings.AppSettings
import com.yonn2222.zapp.data.settings.BECAUSE_WATCHED
import com.yonn2222.zapp.data.settings.CONTINUE_WATCHING
import com.yonn2222.zapp.data.settings.EXPIRING_SOON
import com.yonn2222.zapp.data.settings.FOR_YOU
import com.yonn2222.zapp.data.settings.LIVE_NOW
import com.yonn2222.zapp.data.settings.MY_LIST
import com.yonn2222.zapp.data.settings.YEAR_IN_REVIEW
import com.yonn2222.zapp.data.settings.arrangedHome
import com.yonn2222.zapp.data.settings.defaultHomeEntries
import com.yonn2222.zapp.data.settings.moreHomeEntries
import com.yonn2222.zapp.ui.collections.CollectionsOnHome
import com.yonn2222.zapp.ui.components.HeaderPage
import com.yonn2222.zapp.ui.components.rowTitles
import org.koin.compose.koinInject

private val personalTitles = mapOf(
	YEAR_IN_REVIEW to R.string.year_title,
	CONTINUE_WATCHING to R.string.continue_watching,
	LIVE_NOW to R.string.live_now,
	FOR_YOU to R.string.row_for_you,
	BECAUSE_WATCHED to R.string.row_because_watched,
	EXPIRING_SOON to R.string.row_expiring,
	MY_LIST to R.string.nav_my_list
)

@Composable
fun CustomizeHomeScreen(onMoreRowsClick: () -> Unit, onBackClick: () -> Unit, settings: AppSettings = koinInject()) {
	val listState = rememberLazyListState()
	val rows = rememberHomeRows(listState, areMore = false)

	HeaderPage(stringResource(SettingsPage.Home.title), onBackClick, listState = listState) {
		item {
			SwitchRow(stringResource(R.string.hero_visible), settings.showsHero)
			SwitchRow(stringResource(R.string.hero_auto), settings.changesHero)
			SettingRow(stringResource(R.string.more_rows), onClick = onMoreRowsClick)
			SettingsHeading(stringResource(R.string.customize_home))
		}

		entryList(rows)

		item {
			ResetButton(stringResource(R.string.reset_order_question)) {
				settings.homeRows.reset()
				settings.showsHero.reset()
				settings.changesHero.reset()
			}
		}
	}
}

/** Collections and the rows that are off by default. */
@Composable
fun MoreHomeRowsScreen(onBackClick: () -> Unit) {
	val listState = rememberLazyListState()
	val rows = rememberHomeRows(listState, areMore = true)

	HeaderPage(stringResource(R.string.more_rows), onBackClick, listState = listState) {
		item {
			CollectionsOnHome()
		}

		entryList(rows)
	}
}

/** A row that is off by default comes to the others as soon as it is switched on. */
@Composable
private fun rememberHomeRows(
	listState: LazyListState,
	areMore: Boolean,
	settings: AppSettings = koinInject(),
	rowGroups: RowGroups = koinInject(),
	homeFilter: HomeFilter = koinInject()
): EntryListState {
	val ownRows by settings.ownRows.value.collectAsState()
	val homeRows by settings.homeRows.value.collectAsState()
	val rules = homeFilter.rules
	val entries = defaultHomeEntries(rowGroups, rules, ownRows).map { key ->
		val ownRow = ownRows.find { it.key == key }
		Entry(key, ownRow?.title ?: stringResource((personalTitles + rowTitles).getValue(key)))
	}
	val more = moreHomeEntries(rowGroups, rules).toSet()
	val hidden = arrangedHome(homeRows, rowGroups, rules).hiddenKeys

	return rememberEntryListState(
		entries, settings.homeRows, listState,
		shownAs = { arrangedHome(it, rowGroups, rules) },
		isPart = { (it in more && it in hidden) == areMore }
	)
}

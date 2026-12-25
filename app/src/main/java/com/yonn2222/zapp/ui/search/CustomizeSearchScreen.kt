package com.yonn2222.zapp.ui.search

import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.yonn2222.zapp.R
import com.yonn2222.zapp.data.search.OwnRow
import com.yonn2222.zapp.data.search.OwnRowRepository
import com.yonn2222.zapp.data.search.SearchRepository
import com.yonn2222.zapp.data.settings.AppSettings
import com.yonn2222.zapp.data.settings.CATEGORIES
import com.yonn2222.zapp.data.settings.CLASSIC_MODE
import com.yonn2222.zapp.data.settings.GENRES
import com.yonn2222.zapp.data.settings.RECENT_SEARCHES
import com.yonn2222.zapp.data.settings.defaultSearchSections
import com.yonn2222.zapp.ui.components.HeaderPage
import com.yonn2222.zapp.ui.components.panel.ConfirmPanel
import com.yonn2222.zapp.ui.settings.Entry
import com.yonn2222.zapp.ui.settings.ResetButton
import com.yonn2222.zapp.ui.settings.SettingRow
import com.yonn2222.zapp.ui.settings.SettingsHeading
import com.yonn2222.zapp.ui.settings.SwitchRow
import com.yonn2222.zapp.ui.settings.entryList
import com.yonn2222.zapp.ui.settings.rememberEntryListState
import com.yonn2222.zapp.ui.theme.KinoColors
import com.yonn2222.zapp.ui.theme.KinoSpacing
import com.yonn2222.zapp.ui.theme.KinoType
import kotlinx.coroutines.launch
import org.koin.compose.koinInject

private val sectionTitles = mapOf(
	RECENT_SEARCHES to R.string.recent_searches,
	CATEGORIES to R.string.categories,
	GENRES to R.string.genres,
	CLASSIC_MODE to R.string.whole_mediathek_as_list
)

@Composable
fun CustomizeSearchScreen(
	onBackClick: () -> Unit,
	settings: AppSettings = koinInject(),
	ownRowRepository: OwnRowRepository = koinInject()
) {
	val rows by ownRowRepository.rows.collectAsState()
	// the rows of collections are switched on and off with the settings of home
	val ownRows = rows.filter { it.search != null }
	val sections = defaultSearchSections.map { Entry(it, stringResource(sectionTitles.getValue(it))) }
	val listState = rememberLazyListState()
	val sectionListState = rememberEntryListState(sections, settings.searchSections, listState)

	HeaderPage(stringResource(R.string.customize_search), onBackClick, listState = listState) {
		item {
			SearchOrderRow(settings.searchOrder)
			SettingsHint(stringResource(R.string.sort_hint))
			StandardFilterRow(settings.searchFilter, catalogBroadcasters, stringResource(R.string.filter_hint_search))
			RememberSearchesRows(settings)
			SettingsHeading(stringResource(R.string.search_sections))
		}
		entryList(sectionListState)
		if (ownRows.isNotEmpty()) {
			item { SettingsHeading(stringResource(R.string.own_rows)) }
			items(ownRows, key = { it.key }) { OwnRowEntry(it) }
		}
		item {
			ResetButton(stringResource(R.string.reset_search_question)) {
				settings.searchOrder.reset()
				settings.searchFilter.reset()
				settings.searchSections.reset()
			}
		}
	}
}

@Composable
private fun RememberSearchesRows(settings: AppSettings, searchRepository: SearchRepository = koinInject()) {
	val remembersSearches by settings.remembersSearches.value.collectAsState()
	var isAskingToStop by rememberSaveable { mutableStateOf(false) }
	var isAskingToForget by rememberSaveable { mutableStateOf(false) }
	val scope = rememberCoroutineScope()

	SwitchRow(
		title = stringResource(R.string.remember_searches),
		isOn = remembersSearches,
		onClick = { if (remembersSearches) isAskingToStop = true else settings.remembersSearches.set(true) }
	)
	if (remembersSearches) {
		SettingRow(stringResource(R.string.forget_searches), onClick = { isAskingToForget = true })
	}

	if (isAskingToStop) {
		ConfirmPanel(
			action = stringResource(R.string.stop_remembering),
			icon = R.drawable.lucide_trash_2,
			question = stringResource(R.string.stop_remembering_question),
			onConfirm = {
				settings.remembersSearches.set(false)
				scope.launch { searchRepository.deleteAllQueries() }
			},
			onDismiss = { isAskingToStop = false }
		)
	}
	if (isAskingToForget) {
		ConfirmPanel(
			action = stringResource(R.string.forget_searches),
			icon = R.drawable.lucide_trash_2,
			question = stringResource(R.string.forget_searches_question),
			onConfirm = { scope.launch { searchRepository.deleteAllQueries() } },
			onDismiss = { isAskingToForget = false }
		)
	}
}

@Composable
private fun OwnRowEntry(row: OwnRow) {
	var isOpen by rememberSaveable { mutableStateOf(false) }

	SettingRow(row.title, onClick = { isOpen = true }, detail = row.search?.query?.takeIf { it != row.title })
	if (isOpen) {
		EditRowPanel(row, onDismiss = { isOpen = false })
	}
}

/** Explains the row above. */
@Composable
private fun SettingsHint(text: String) {
	Text(
		text = text,
		modifier = Modifier
			.padding(horizontal = KinoSpacing.PageMargin + 18.dp)
			.padding(top = 6.dp, bottom = 4.dp),
		color = KinoColors.TextSecondary,
		style = KinoType.Meta
	)
}

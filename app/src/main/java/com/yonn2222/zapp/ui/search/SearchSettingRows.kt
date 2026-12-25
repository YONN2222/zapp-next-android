package com.yonn2222.zapp.ui.search

import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringResource
import com.yonn2222.zapp.R
import com.yonn2222.zapp.data.search.SearchFilter
import com.yonn2222.zapp.data.search.SearchOrder
import com.yonn2222.zapp.data.settings.Setting
import com.yonn2222.zapp.ui.settings.ChoiceRow
import com.yonn2222.zapp.ui.settings.SettingRow

// The search and the classic mode have the same settings with values of their own.

@Composable
fun SearchOrderRow(setting: Setting<SearchOrder>) {
	ChoiceRow(stringResource(R.string.sort_order), setting, SearchOrder.entries) { stringResource(orderText(it)) }
}

@StringRes
private fun orderText(order: SearchOrder): Int = when (order) {
	SearchOrder.Relevance -> R.string.sort_relevance
	SearchOrder.Newest -> R.string.sort_newest
	SearchOrder.Shortest -> R.string.sort_shortest
	SearchOrder.Longest -> R.string.sort_longest
}

/** @param broadcasters names by their keys */
@Composable
fun StandardFilterRow(setting: Setting<SearchFilter>, broadcasters: Map<String, String>, hint: String? = null) {
	val filter by setting.value.collectAsState()
	var isOpen by rememberSaveable { mutableStateOf(false) }
	val title = stringResource(R.string.standard_filter)
	val parts = filterParts(filter, broadcasters).joinToString { it.text }

	SettingRow(title, onClick = { isOpen = true }, detail = parts.ifEmpty { stringResource(R.string.filter_none) })
	if (isOpen) {
		FilterPanel(filter, broadcasters, setting::set, onDismiss = { isOpen = false }, title, hint)
	}
}

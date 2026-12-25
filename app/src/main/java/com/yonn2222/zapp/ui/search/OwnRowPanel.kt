package com.yonn2222.zapp.ui.search

import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier

import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.yonn2222.zapp.R
import com.yonn2222.zapp.data.search.OwnRow
import com.yonn2222.zapp.data.search.OwnRowRepository
import com.yonn2222.zapp.data.search.SearchRequest
import com.yonn2222.zapp.data.usage.UsageEvent
import com.yonn2222.zapp.data.usage.UsageNumbers
import com.yonn2222.zapp.ui.components.GlassChip
import com.yonn2222.zapp.ui.components.panel.GlassPanel
import com.yonn2222.zapp.ui.components.panel.NameForm
import com.yonn2222.zapp.ui.components.panel.PanelAction
import com.yonn2222.zapp.ui.components.panel.PanelText
import org.koin.compose.koinInject

/** Saves a search as a row of home, or opens the row if there already is one. */
@Composable
fun SaveRowChip(search: SearchRequest, ownRowRepository: OwnRowRepository = koinInject()) {
	val rows by ownRowRepository.rows.collectAsState()
	val savedRow = rows.find { it.search == search }
	var isOpen by rememberSaveable { mutableStateOf(false) }

	GlassChip(
		text = stringResource(if (savedRow == null) R.string.save_as_row else R.string.saved_as_row),
		onClick = { isOpen = true },
		icon = if (savedRow == null) R.drawable.lucide_list_plus else R.drawable.lucide_check
	)
	if (isOpen) {
		if (savedRow == null) {
			SaveRowPanel(search, onDismiss = { isOpen = false })
		} else {
			EditRowPanel(savedRow, onDismiss = { isOpen = false })
		}
	}
}

@Composable
private fun SaveRowPanel(
	search: SearchRequest,
	onDismiss: () -> Unit,
	ownRowRepository: OwnRowRepository = koinInject(),
	usageNumbers: UsageNumbers = koinInject()
) {
	var isFull by remember { mutableStateOf(false) }

	GlassPanel(stringResource(R.string.save_as_row), onDismiss) {
		if (isFull) {
			PanelText(stringResource(R.string.own_rows_full), Modifier.padding(bottom = 8.dp))
		} else {
			NameForm(search.query, stringResource(R.string.own_row_name)) { name ->
				if (ownRowRepository.save(name, search)) {
					usageNumbers.count(UsageEvent.OwnRowSaved)
					onDismiss()
				} else {
					isFull = true
				}
			}
			PanelText(stringResource(R.string.own_row_hint), Modifier.padding(vertical = 8.dp))
		}
	}
}

/** Renames or deletes a row. */
@Composable
fun EditRowPanel(
	row: OwnRow,
	onDismiss: () -> Unit,
	ownRowRepository: OwnRowRepository = koinInject()
) {
	GlassPanel(row.title, onDismiss) {
		NameForm(row.title, stringResource(R.string.own_row_name)) { name ->
			ownRowRepository.rename(row.key, name)
			onDismiss()
		}
		PanelAction(
			text = stringResource(R.string.delete_row),
			icon = R.drawable.lucide_trash_2,
			onClick = {
				onDismiss()
				ownRowRepository.delete(row.key)
			},
			isDestructive = true
		)
	}
}


package com.yonn2222.zapp.ui.home

import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.yonn2222.zapp.R
import com.yonn2222.zapp.data.catalog.CatalogItem
import com.yonn2222.zapp.data.library.PersistedMediathekShow
import com.yonn2222.zapp.ui.components.CatalogCard
import com.yonn2222.zapp.ui.components.RowSection
import com.yonn2222.zapp.ui.components.expiryText
import com.yonn2222.zapp.ui.components.showsPosters
import com.yonn2222.zapp.ui.library.StartedShowCard

/** Started videos with their progress. */
@Composable
fun ContinueWatchingRow(
	shows: List<PersistedMediathekShow>,
	onShowClick: (PersistedMediathekShow) -> Unit,
	onShowAllClick: (() -> Unit)?
) {
	RowSection(stringResource(R.string.continue_watching), onShowAllClick = onShowAllClick) {
		items(shows, key = { it.id }) { show ->
			StartedShowCard(show, onClick = { onShowClick(show) })
		}
	}
}

/** Row without a page of its own, for example what the user has remembered. */
@Composable
fun ItemsRow(
	title: String,
	items: List<CatalogItem>,
	onItemClick: (CatalogItem) -> Unit,
	/** Says on a card that it ends soon, for "Meine Liste". */
	showsExpiry: Boolean = false,
	onShowAllClick: (() -> Unit)? = null
) {
	val showsPosters = showsPosters(items)

	RowSection(title, onShowAllClick = onShowAllClick) {
		items(items, key = { it.libraryId }) { item ->
			val note = if (showsExpiry) expiryText(item.availableUntil) else null
			CatalogCard(item, showsPosters, onClick = { onItemClick(item) }, note = note)
		}
	}
}

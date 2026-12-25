package com.yonn2222.zapp.ui.grid

import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.yonn2222.zapp.data.catalog.CatalogItem
import com.yonn2222.zapp.data.catalog.CatalogPage
import com.yonn2222.zapp.ui.components.HeaderPage
import com.yonn2222.zapp.ui.components.LoadAhead
import com.yonn2222.zapp.ui.components.catalogGrid
import com.yonn2222.zapp.ui.components.endOfList
import com.yonn2222.zapp.ui.components.itemsPerLine

import com.yonn2222.zapp.ui.components.pageStatus
import com.yonn2222.zapp.ui.components.rowTitle
import com.yonn2222.zapp.ui.components.rowTitles
import com.yonn2222.zapp.ui.components.showsPosters
import org.koin.androidx.compose.koinViewModel
import org.koin.core.parameter.parametersOf

/**
 * Everything of one row.
 *
 * @param pages where the row can be, several pages are joined
 */
@Composable
fun GridScreen(
	pages: List<CatalogPage>,
	rowKey: String,
	onItemClick: (CatalogItem) -> Unit,
	onBackClick: () -> Unit
) {
	val viewModel: GridViewModel = koinViewModel(key = "$pages $rowKey") { parametersOf(pages, rowKey) }
	val state by viewModel.state.collectAsStateWithLifecycle()
	val row = state.row
	val isPoster = showsPosters(row?.items.orEmpty())
	val itemsPerLine = itemsPerLine(isPoster)

	// the title of a group is known before its row is loaded
	val title = row?.let { rowTitle(it) } ?: rowTitles[rowKey]?.let { stringResource(it) }

	val listState = rememberLazyListState()

	LoadAhead(listState, nextPage = row?.items?.size?.takeIf { row.hasMoreItems }, viewModel::loadMore)

	HeaderPage(title.orEmpty(), onBackClick, listState = listState) {
		if (row == null) {
			pageStatus(state.isLoading, onRetryClick = viewModel::loadMore)
		} else {
			catalogGrid(row.items, isPoster, itemsPerLine, onItemClick)
			endOfList(state.isLoading, state.hasFailed, onRetryClick = viewModel::loadMore)
		}
	}
}

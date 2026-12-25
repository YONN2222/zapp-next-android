package com.yonn2222.zapp.ui.home

import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.LifecycleStartEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.yonn2222.zapp.R
import com.yonn2222.zapp.data.catalog.CatalogItem
import com.yonn2222.zapp.data.catalog.CatalogPage
import com.yonn2222.zapp.data.catalog.JoinedRow
import com.yonn2222.zapp.ui.components.CatalogRowSection
import com.yonn2222.zapp.ui.components.HeaderPage
import com.yonn2222.zapp.ui.components.LoadRowsAhead
import com.yonn2222.zapp.ui.components.PageRefresh
import com.yonn2222.zapp.ui.components.pageMessage
import com.yonn2222.zapp.ui.components.pageStatus
import com.yonn2222.zapp.ui.television.CatalogStagePage
import com.yonn2222.zapp.ui.theme.isTelevision
import org.koin.androidx.compose.koinViewModel
import org.koin.core.parameter.parametersOf

/** Series, films or documentaries of all broadcasters. */
@Composable
fun CategoryScreen(
	page: CatalogPage,
	onItemClick: (CatalogItem) -> Unit,
	onPlayClick: (CatalogItem) -> Unit,
	onShowAllClick: (JoinedRow) -> Unit,
	onBroadcastersClick: () -> Unit,
	onBackClick: () -> Unit
) {
	val viewModel: PageViewModel = koinViewModel(key = page.name) { parametersOf(page) }
	val state by viewModel.state.collectAsStateWithLifecycle()
	val isRefreshing by viewModel.isRefreshing.collectAsStateWithLifecycle()
	val listState = rememberLazyListState()

	LoadRowsAhead(listState, state.rows)

	LifecycleStartEffect(viewModel) {
		viewModel.load()
		onStopOrDispose { }
	}

	val rows: LazyListScope.() -> Unit = {
		if (state.areChannelsOff) {
			pageMessage(R.string.all_channels_off, R.string.broadcasters, onBroadcastersClick)
		} else if (state.rows.isEmpty()) {
			pageStatus(state.isLoading, onRetryClick = viewModel::load)
		}

		items(state.rows, key = { it.key }) { row ->
			CatalogRowSection(row, onItemClick, onShowAllClick = { onShowAllClick(row) })
		}
	}

	if (isTelevision()) {
		val firstItem = state.rows.firstOrNull()?.items?.firstOrNull()
		CatalogStagePage(firstItem, isReady = true, listState, onPlayClick, onItemClick, rows)
		return
	}

	HeaderPage(
		title = stringResource(categoryTitle(page)),
		onBackClick = onBackClick,
		refresh = PageRefresh(isRefreshing, viewModel::refresh),
		listState = listState,
		content = rows
	)
}

package com.yonn2222.zapp.ui.television

import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.yonn2222.zapp.R
import com.yonn2222.zapp.data.catalog.CatalogItem
import com.yonn2222.zapp.data.library.MediathekShow
import com.yonn2222.zapp.ui.components.GlassButton
import com.yonn2222.zapp.ui.components.PrimaryButton
import com.yonn2222.zapp.ui.components.pageStatus
import com.yonn2222.zapp.ui.home.HomeViewModel
import org.koin.androidx.compose.koinViewModel

/**
 * "Start" and the categories.
 *
 * @param item large at the start of the page, null if the user does not want it
 * @param isReady false as long as the item is not known, so the focus does not begin in the rows
 */
@Composable
fun CatalogStagePage(
	item: CatalogItem?,
	isReady: Boolean,
	listState: LazyListState,
	onPlayClick: (CatalogItem) -> Unit,
	onItemClick: (CatalogItem) -> Unit,
	rows: LazyListScope.() -> Unit
) {
	val homeViewModel: HomeViewModel = koinViewModel()
	val continueWatching by homeViewModel.continueWatching.collectAsStateWithLifecycle()
	val isStarted = item != null && continueWatching.any { it.mediathekShow.belongsTo(item) }

	StagePage(
		start = item?.let { stageInfo(it) },
		buttons = {
			if (item != null) {
				PrimaryButton(
					text = stringResource(if (isStarted) R.string.continue_watching else R.string.play),
					icon = R.drawable.lucide_play,
					onClick = { onPlayClick(item) }
				)
				GlassButton(stringResource(R.string.more_info), icon = null, onClick = { onItemClick(item) })
			}
		},
		listState = listState
	) {
		if (isReady) rows() else pageStatus(isLoading = true, onRetryClick = {})
	}
}

/** An episode belongs to its series. */
private fun MediathekShow.belongsTo(item: CatalogItem) = apiId == item.libraryId || seriesId == item.libraryId

package com.yonn2222.zapp.ui.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.yonn2222.zapp.R
import com.yonn2222.zapp.ui.theme.KinoColors
import com.yonn2222.zapp.ui.theme.KinoSpacing
import com.yonn2222.zapp.ui.theme.KinoType
import kotlinx.coroutines.flow.first

private const val ENTRIES_LEFT = 6

/** End of a list whose pages are loaded with [LoadAhead]. */
fun LazyListScope.endOfList(isLoading: Boolean, hasFailed: Boolean, onRetryClick: () -> Unit) {
	when {
		isLoading -> item { LoadingIndicator() }
		hasFailed -> item { LoadingError(onRetryClick) }
	}
}

/** Like [endOfList] for a filtered list. Asks before it goes on, if a page has brought nothing to show. */
fun LazyListScope.endOfResults(isLoading: Boolean, hasFailed: Boolean, hasMore: Boolean, onLoadMore: () -> Unit) {
	endOfList(isLoading, hasFailed, onLoadMore)
	if (hasMore && !isLoading && !hasFailed) {
		item {
			GlassButton(
				text = stringResource(R.string.search_further),
				icon = R.drawable.lucide_search,
				onClick = onLoadMore,
				modifier = Modifier
					.fillMaxWidth()
					.padding(horizontal = KinoSpacing.PageMargin, vertical = 20.dp)
			)
		}
	}
}

/**
 * Loads the next page when only a few entries of the list are left.
 *
 * @param nextPage different for every page, null if there are no more. For a filtered list the
 * number of visible entries, so a filter that fits to nothing does not load for ever.
 * @param isLoading the next page waits for the end of this one
 */
@Composable
fun LoadAhead(listState: LazyListState, nextPage: Any?, onLoadMore: () -> Unit, isLoading: Boolean = false) {
	val currentOnLoadMore by rememberUpdatedState(onLoadMore)
	val isStillLoading by rememberUpdatedState(isLoading)

	LaunchedEffect(listState, nextPage) {
		if (nextPage != null) {
			// until then the list only knows its entries from before
			withFrameNanos {}
			snapshotFlow { !isStillLoading && listState.entriesLeft() <= ENTRIES_LEFT }.first { it }
			currentOnLoadMore()
		}
	}
}

private fun LazyListState.entriesLeft(): Int {
	val lastVisible = layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
	return layoutInfo.totalItemsCount - 1 - lastVisible
}

@Composable
fun LoadingIndicator() {
	Column(
		modifier = Modifier
			.fillMaxWidth()
			.padding(32.dp),
		horizontalAlignment = Alignment.CenterHorizontally
	) {
		CircularProgressIndicator(color = KinoColors.Text)
	}
}

@Composable
private fun LoadingError(onRetryClick: () -> Unit) {
	Column(
		Modifier
			.fillMaxWidth()
			.padding(horizontal = KinoSpacing.PageMargin, vertical = 20.dp)
			.semantics { liveRegion = LiveRegionMode.Polite }
	) {
		Text(
			text = stringResource(R.string.catalog_unavailable),
			color = KinoColors.TextSecondary,
			style = KinoType.Meta
		)
		GlassButton(
			text = stringResource(R.string.try_again),
			icon = R.drawable.lucide_rotate_cw,
			onClick = onRetryClick,
			modifier = Modifier
				.fillMaxWidth()
				.padding(top = 10.dp)
		)
	}
}

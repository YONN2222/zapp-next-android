package com.yonn2222.zapp.ui.search

import androidx.annotation.StringRes
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.yonn2222.zapp.R
import com.yonn2222.zapp.data.catalog.CatalogItem
import com.yonn2222.zapp.data.catalog.CatalogItemKind
import com.yonn2222.zapp.data.catalog.withoutSeries
import com.yonn2222.zapp.data.search.CatalogResults
import com.yonn2222.zapp.data.search.SearchFilter
import com.yonn2222.zapp.ui.components.GlassChip
import com.yonn2222.zapp.ui.components.MediaRow
import com.yonn2222.zapp.ui.components.catalogGrid
import com.yonn2222.zapp.ui.components.endOfResults
import com.yonn2222.zapp.ui.components.factsText
import com.yonn2222.zapp.ui.television.RESULTS_PER_LINE
import com.yonn2222.zapp.ui.theme.KinoColors
import com.yonn2222.zapp.ui.theme.KinoSpacing
import com.yonn2222.zapp.ui.theme.KinoType

/** No broadcaster marks films, so every long video counts as one. */
private const val MIN_FILM_SECONDS = 60 * 60

enum class SearchTab(@StringRes val label: Int) {
	All(R.string.filter_all),
	Series(R.string.category_series),
	Films(R.string.category_films),
	Videos(R.string.filter_videos);

	fun contains(item: CatalogItem): Boolean {
		val isFilm = (item.durationSeconds ?: 0) >= MIN_FILM_SECONDS

		return when (this) {
			All -> true
			Series -> item.kind == CatalogItemKind.Series
			Films -> item.kind == CatalogItemKind.Video && isFilm
			Videos -> item.kind == CatalogItemKind.Video && !isFilm
		}
	}
}

/** @param items results that belong to the tab */
fun LazyListScope.searchResults(
	state: SearchState<CatalogResults>,
	items: List<CatalogItem>,
	tab: SearchTab,
	canSaveRow: Boolean,
	/** On televisions. */
	isGrid: Boolean,
	onTabClick: (SearchTab) -> Unit,
	onFilterChange: (SearchFilter) -> Unit,
	onItemClick: (CatalogItem) -> Unit,
	onLoadMore: () -> Unit
) {
	item { Tabs(tab, onTabClick) }
	item {
		FilterChips(state.request.filter, catalogBroadcasters, onFilterChange, stringResource(R.string.filter_hint_search)) {
			if (canSaveRow && state.results?.results.orEmpty().isNotEmpty()) {
				SaveRowChip(state.request)
			}
		}
	}

	if (items.isEmpty() && !state.isLoading && !state.hasFailed) {
		item { NoResults(state.request.query) }
	}
	if (isGrid) {
		catalogGrid(items, isPoster = false, RESULTS_PER_LINE, onItemClick)
	} else items(items, key = { it.libraryId }) { item ->
		MediaRow(
			title = item.title.withoutSeries(item.subtitle),
			facts = factsText(item),
			imageUrl = item.landscapeImageUrl ?: item.portraitImageUrl,
			onClick = { onItemClick(item) }
		)
	}
	endOfResults(state.isLoading, state.hasFailed, state.results?.nextPages.orEmpty().isNotEmpty(), onLoadMore)
}

@Composable
private fun Tabs(selected: SearchTab, onClick: (SearchTab) -> Unit) {
	Row(
		modifier = Modifier
			.horizontalScroll(rememberScrollState())
			.padding(horizontal = KinoSpacing.PageMargin)
			.selectableGroup(),
		horizontalArrangement = Arrangement.spacedBy(8.dp)
	) {
		SearchTab.entries.forEach { tab ->
			GlassChip(stringResource(tab.label), onClick = { onClick(tab) }, isSelected = tab == selected)
		}
	}
}

@Composable
fun NoResults(query: String) {
	Text(
		text = if (query.isEmpty()) {
			stringResource(R.string.no_results_without_query)
		} else {
			stringResource(R.string.no_results, query)
		},
		modifier = Modifier.padding(horizontal = KinoSpacing.PageMargin, vertical = 20.dp),
		color = KinoColors.TextSecondary,
		style = KinoType.Facts
	)
}

package com.yonn2222.zapp.ui.search

import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.yonn2222.zapp.R
import com.yonn2222.zapp.data.catalog.CatalogItem
import com.yonn2222.zapp.data.catalog.CatalogPage
import com.yonn2222.zapp.data.settings.AppSettings
import com.yonn2222.zapp.data.settings.CATEGORIES
import com.yonn2222.zapp.data.settings.RECENT_SEARCHES
import com.yonn2222.zapp.data.settings.defaultSearchSections
import com.yonn2222.zapp.ui.components.GlassIconButton
import com.yonn2222.zapp.ui.components.GlassTextField
import com.yonn2222.zapp.ui.components.HeaderPage
import com.yonn2222.zapp.ui.components.LoadAhead
import com.yonn2222.zapp.ui.television.TelevisionSearch
import com.yonn2222.zapp.ui.theme.isTelevision
import org.koin.androidx.compose.koinViewModel
import org.koin.compose.koinInject

/** Searches in all broadcasters. Without a query it offers recent searches, categories and genres. */
@Composable
fun SearchScreen(
	onItemClick: (CatalogItem) -> Unit,
	onCategoryClick: (CatalogPage) -> Unit,
	onGenreClick: (group: String) -> Unit,
	onClassicClick: () -> Unit,
	onCustomizeClick: () -> Unit,
	viewModel: SearchViewModel = koinViewModel(),
	settings: AppSettings = koinInject()
) {
	val state by viewModel.session.state.collectAsStateWithLifecycle()
	val recentSearches by viewModel.recentSearches.collectAsStateWithLifecycle()
	val sectionOrder by settings.searchSections.value.collectAsState()

	val text = rememberTextFieldState()
	var tab by rememberSaveable { mutableStateOf(SearchTab.All) }
	val items = state.results?.results.orEmpty().map { it.item }.filter(tab::contains)
	val hasMore = state.results?.nextPages.orEmpty().isNotEmpty()
	val listState = rememberListState(state.request.toString() + tab)
	val focusManager = LocalFocusManager.current

	val isTelevision = isTelevision()
	// the rail already has the categories
	val visibleSections = sectionOrder.visibleKeys(defaultSearchSections) - if (isTelevision) setOf(CATEGORIES) else emptySet()

	SendQuery(text, viewModel.session)
	HideKeyboardWhileScrolling(listState)
	LoadAhead(listState, nextPage = items.size.takeIf { hasMore }, viewModel.session::loadMore, state.isLoading)

	val content: LazyListScope.() -> Unit = {
		if (state.request.query.isEmpty()) {
			searchStart(
				sections = if (settings.isKids) listOf(RECENT_SEARCHES) else visibleSections,
				recentSearches = recentSearches,
				onSearchClick = {
					focusManager.clearFocus()
					text.setTextAndPlaceCursorAtEnd(it)
				},
				onForgetClick = viewModel::forgetSearch,
				onCategoryClick = onCategoryClick,
				onGenreClick = onGenreClick,
				onClassicClick = onClassicClick,
				onCustomizeClick = onCustomizeClick
			)
		} else {
			searchResults(
				state = state,
				items = items,
				tab = tab,
				canSaveRow = !settings.isKids,
				isGrid = isTelevision,
				onTabClick = { tab = it },
				onFilterChange = viewModel.session::changeFilter,
				onItemClick = {
					viewModel.rememberSearch()
					onItemClick(it)
				},
				onLoadMore = viewModel.session::loadMore
			)
		}
	}

	if (isTelevision) {
		TelevisionSearch(
			text = text,
			placeholder = stringResource(R.string.nav_search),
			listState = listState,
			onCustomizeClick = onCustomizeClick.takeIf { !settings.isKids },
			content = content
		)
		return
	}

	HeaderPage(
		title = stringResource(R.string.nav_search),
		listState = listState,
		action = {
			if (!settings.isKids) {
				GlassIconButton(
					icon = R.drawable.lucide_sliders_horizontal,
					contentDescription = stringResource(R.string.customize_search),
					onClick = onCustomizeClick
				)
			}
		},
		searchField = {
			GlassTextField(
				state = text,
				placeholder = stringResource(R.string.search_prompt),
				onSubmit = viewModel::rememberSearch,
				icon = R.drawable.lucide_search,
				imeAction = ImeAction.Search
			)
		},
		content = content
	)
}

/** @param content the list starts at its top again when this changes, but not when the page comes back */
@Composable
fun rememberListState(content: String): LazyListState {
	return rememberSaveable(content, saver = LazyListState.Saver) { LazyListState() }
}

@Composable
fun HideKeyboardWhileScrolling(listState: LazyListState) {
	val focusManager = LocalFocusManager.current
	// there the focus is what scrolls
	if (isTelevision()) return

	LaunchedEffect(listState.isScrollInProgress) {
		if (listState.isScrollInProgress) focusManager.clearFocus()
	}
}

@Composable
fun SendQuery(text: TextFieldState, session: SearchSession<*>) {
	LaunchedEffect(text, session) {
		snapshotFlow { text.text.toString() }.collect(session::changeQuery)
	}
}

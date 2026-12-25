package com.yonn2222.zapp.ui.search

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.yonn2222.zapp.data.search.CatalogSearch
import com.yonn2222.zapp.data.search.SearchRepository
import com.yonn2222.zapp.data.settings.AppSettings
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

private const val RECENT_SEARCHES = 8

class SearchViewModel(
	catalogSearch: CatalogSearch,
	private val searchRepository: SearchRepository,
	settings: AppSettings
) : ViewModel() {

	val session = SearchSession(
		scope = viewModelScope,
		standardFilter = settings.searchFilter.value,
		order = settings.searchOrder.value,
		showsAllWithoutQuery = false,
		load = catalogSearch::load
	)

	val recentSearches = searchRepository.getLastQueries(RECENT_SEARCHES)
		.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

	/** Remembers the current query, if the user wants that. */
	fun rememberSearch() {
		viewModelScope.launch { searchRepository.saveQuery(session.state.value.request.query) }
	}

	fun forgetSearch(query: String) {
		viewModelScope.launch { searchRepository.deleteQuery(query) }
	}
}

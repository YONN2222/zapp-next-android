package com.yonn2222.zapp.ui.classic

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.yonn2222.zapp.data.library.MediathekRepository
import com.yonn2222.zapp.data.library.MediathekShow
import com.yonn2222.zapp.data.library.PersistedMediathekShow
import com.yonn2222.zapp.data.library.SavedItemRepository
import com.yonn2222.zapp.data.search.MediathekSearch
import com.yonn2222.zapp.data.search.MediathekResults
import com.yonn2222.zapp.data.search.SearchRepository
import com.yonn2222.zapp.data.settings.AppSettings
import com.yonn2222.zapp.ui.search.SearchSession
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class ClassicViewModel(
	mediathekSearch: MediathekSearch,
	private val searchRepository: SearchRepository,
	private val mediathekRepository: MediathekRepository,
	private val savedItemRepository: SavedItemRepository,
	settings: AppSettings
) : ViewModel() {

	/** Library ids of what is on the list. */
	val savedIds = savedItemRepository.getSavedTitles()
		.map { titles -> titles.map { it.libraryId }.toSet() }
		.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptySet())

	fun toggleSaved(show: MediathekShow) {
		viewModelScope.launch { savedItemRepository.toggle(show) }
	}

	val session = SearchSession(
		scope = viewModelScope,
		standardFilter = settings.classicFilter.value,
		order = settings.classicOrder.value,
		showsAllWithoutQuery = true,
		load = { request, previous: MediathekResults? -> flow { emit(mediathekSearch.load(request, previous)) } }
	)

	/** Remembers the current query, if the user wants that. */
	fun rememberSearch() {
		viewModelScope.launch { searchRepository.saveQuery(session.state.value.request.query) }
	}

	/** Only shows of the library can be played. */
	fun saveToLibrary(show: MediathekShow, onSaved: (PersistedMediathekShow) -> Unit) {
		viewModelScope.launch { onSaved(mediathekRepository.persistOrUpdateShow(show).first()) }
	}
}

package com.yonn2222.zapp.ui.classic

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.yonn2222.zapp.data.library.MediathekRepository
import com.yonn2222.zapp.data.library.MediathekShow
import com.yonn2222.zapp.data.library.PersistedMediathekShow
import com.yonn2222.zapp.data.library.SavedItemRepository
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class ClassicDetailsViewModel(
	private val show: MediathekShow,
	private val mediathekRepository: MediathekRepository,
	private val savedItemRepository: SavedItemRepository
) : ViewModel() {

	val isOnList = savedItemRepository.getSavedTitles()
		.map { titles -> titles.any { it.libraryId == show.apiId } }
		.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), false)

	/** Null as long as the user has done nothing with the show. */
	val savedShow = mediathekRepository.getPersistedShowByApiId(show.apiId)
		.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

	fun saveToLibrary(onSaved: (PersistedMediathekShow) -> Unit) {
		viewModelScope.launch { onSaved(mediathekRepository.persistOrUpdateShow(show).first()) }
	}

	fun toggleOnList() {
		viewModelScope.launch { savedItemRepository.toggle(show) }
	}

	fun toggleWatched() = saveToLibrary { saved ->
		viewModelScope.launch {
			if (saved.isFinished) {
				mediathekRepository.resetPlaybackPosition(show.apiId)
			} else {
				mediathekRepository.markAsPlayed(show.apiId)
			}
		}
	}
}

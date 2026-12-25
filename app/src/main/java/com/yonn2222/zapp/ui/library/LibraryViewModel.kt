package com.yonn2222.zapp.ui.library

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.yonn2222.zapp.data.library.MediathekRepository
import com.yonn2222.zapp.data.library.SavedItemRepository
import com.yonn2222.zapp.data.library.withoutCopies
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** Started, remembered and downloaded shows. Everything comes from the device, so it works offline. */
class LibraryViewModel(
	private val library: MediathekRepository,
	private val savedItemRepository: SavedItemRepository
) : ViewModel() {

	/** Null until the library is read. */
	val entries: StateFlow<Map<LibrarySection, List<LibraryEntry>>?> = combine(
		library.getShowsToContinue(),
		savedItemRepository.getSavedTitles(),
		library.getDownloads()
	) { started, saved, downloads ->
		mapOf(
			LibrarySection.ContinueWatching to started.map(LibraryEntry::Started),
			LibrarySection.Saved to withoutCopies(saved).mapNotNull { title ->
				title.item?.let(LibraryEntry::Saved) ?: title.show?.let(LibraryEntry::SavedVideo)
			},
			LibrarySection.Downloads to downloads.map(LibraryEntry::Download)
		)
	}.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

	fun removeFromContinueWatching(entry: LibraryEntry.Started) {
		viewModelScope.launch { library.resetPlaybackPosition(entry.id) }
	}

	fun removeSaved(entry: LibraryEntry) {
		viewModelScope.launch { savedItemRepository.remove(entry.id) }
	}
}

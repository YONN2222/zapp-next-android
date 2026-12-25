package com.yonn2222.zapp.ui.collections

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.yonn2222.zapp.data.collections.CollectionOrder
import com.yonn2222.zapp.data.collections.CollectionRepository
import com.yonn2222.zapp.data.collections.OwnCollection
import com.yonn2222.zapp.data.library.KeptTitle
import com.yonn2222.zapp.data.search.OwnRow
import com.yonn2222.zapp.data.search.OwnRowRepository
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** For every place that shows or changes collections. */
class CollectionViewModel(
	private val repository: CollectionRepository,
	private val ownRowRepository: OwnRowRepository
) : ViewModel() {

	/** Null until they are read. */
	val collections: StateFlow<List<OwnCollection>?> = repository.getCollections()
		.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

	/** To know which collections are rows of home. */
	val ownRows: StateFlow<List<OwnRow>> = ownRowRepository.rows

	/** @param title goes into the new collection at once */
	fun create(name: String, title: KeptTitle? = null) {
		viewModelScope.launch {
			val id = repository.create(name)
			if (id != null && title != null) {
				repository.toggle(title, id)
			}
		}
	}

	fun toggle(title: KeptTitle, collectionId: String) {
		viewModelScope.launch { repository.toggle(title, collectionId) }
	}

	fun rename(id: String, name: String) {
		viewModelScope.launch { repository.rename(id, name) }
	}

	/** @param onDone not before, because a page that is left takes its running work with it */
	fun delete(id: String, onDone: () -> Unit) {
		viewModelScope.launch {
			repository.delete(id)
			onDone()
		}
	}

	fun sort(id: String, order: CollectionOrder) {
		viewModelScope.launch { repository.sort(id, order) }
	}

	fun move(libraryId: String, collectionId: String, step: Int) {
		viewModelScope.launch { repository.move(libraryId, collectionId, step) }
	}

	fun toggleOnHome(collection: OwnCollection) {
		ownRowRepository.toggleCollection(collection.id, collection.name)
	}
}

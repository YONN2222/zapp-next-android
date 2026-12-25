package com.yonn2222.zapp.ui.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.yonn2222.zapp.data.catalog.CatalogItem
import com.yonn2222.zapp.data.collections.CollectionRepository
import com.yonn2222.zapp.data.collections.OwnCollection
import com.yonn2222.zapp.data.history.HistoryRepository
import com.yonn2222.zapp.data.history.YearInReview
import com.yonn2222.zapp.data.history.yearInReview
import com.yonn2222.zapp.data.history.yearOfCard
import com.yonn2222.zapp.data.library.MediathekRepository
import com.yonn2222.zapp.data.library.SavedItemRepository
import com.yonn2222.zapp.data.search.OwnRow
import com.yonn2222.zapp.data.search.OwnRowRepository
import com.yonn2222.zapp.data.settings.AppSettings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import timber.log.Timber

private const val CONTINUE_WATCHING_ITEMS = 20

/** Personal content of the home page, its catalog rows come from [PageViewModel]. */
class HomeViewModel(
	mediathekRepository: MediathekRepository,
	private val savedItemRepository: SavedItemRepository,
	private val ownRowRepository: OwnRowRepository,
	collectionRepository: CollectionRepository,
	historyRepository: HistoryRepository,
	private val settings: AppSettings
) : ViewModel() {

	/** By the key of their row, only those that have something in them. */
	val collectionRows: StateFlow<Map<String, OwnCollection>> =
		combine(ownRowRepository.rows, collectionRepository.getCollections()) { rows, collections ->
			rows.mapNotNull { row ->
				val collection = collections.find { it.id == row.collectionId && it.shows.isNotEmpty() }
				collection?.let { row.key to it }
			}.toMap()
		}.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyMap())

	/** The year of the card on home, null outside of December and January or with too little to tell. */
	val year: StateFlow<YearInReview?> =
		combine(historyRepository.getEntries(), settings.remembersHistory.value) { entries, remembers ->
			yearOfCard()?.takeIf { remembers && !settings.isKids }?.let { yearInReview(it, entries) }
		}
			.flowOn(Dispatchers.Default)
			.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

	val continueWatching = mediathekRepository.getShowsToContinue()
		.map { it.take(CONTINUE_WATCHING_ITEMS) }
		.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

	val savedItems = savedItemRepository.getSavedItems()
		.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

	private val _ownRows = MutableStateFlow(emptyMap<OwnRow, List<CatalogItem>>())

	/** Rows the user has made of searches, only those that are loaded. */
	val ownRows: StateFlow<Map<OwnRow, List<CatalogItem>>> = _ownRows
	private var ownRowsJob: Job? = null

	/** Only asks for rows whose items are too old, or for all if the user wants current ones. */
	fun loadOwnRows(isRefresh: Boolean = false) {
		val hidden = settings.homeRows.value.value.hiddenKeys
		val rows = ownRowRepository.rows.value.filter { it.search != null && it.key !in hidden }

		_ownRows.update { loadedRows -> loadedRows.filterKeys { it in rows } }

		ownRowsJob?.cancel()
		ownRowsJob = viewModelScope.launch {
			rows.forEach { row ->
				ownRowRepository.loadItems(row, isRefresh)
					.catch { Timber.w(it, "could not load an own row") }
					.collect { items -> _ownRows.update { it + (row to items) } }
			}
		}
	}

	fun toggleSaved(item: CatalogItem) {
		viewModelScope.launch { savedItemRepository.toggle(item) }
	}
}

package com.yonn2222.zapp.ui.grid

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.yonn2222.zapp.data.catalog.CatalogPage
import com.yonn2222.zapp.data.catalog.CatalogRepository
import com.yonn2222.zapp.data.catalog.CatalogRow
import com.yonn2222.zapp.data.catalog.CatalogUnavailableException
import com.yonn2222.zapp.data.catalog.HomeFilter
import com.yonn2222.zapp.data.catalog.JoinedRow
import com.yonn2222.zapp.data.catalog.RowGroups
import com.yonn2222.zapp.data.catalog.defaultRowOrder
import com.yonn2222.zapp.data.catalog.interleave
import com.yonn2222.zapp.data.catalog.joinRows
import com.yonn2222.zapp.data.catalog.loadEach
import com.yonn2222.zapp.data.catalog.withoutCopies
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.last
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import timber.log.Timber

data class GridState(
	val row: JoinedRow? = null,
	val isLoading: Boolean = true,
	val hasFailed: Boolean = false
)

/**
 * All items of one row, more of them are loaded from every broadcaster of the row.
 *
 * @param rowKey [JoinedRow.key]
 */
class GridViewModel(
	private val pages: List<CatalogPage>,
	private val rowKey: String,
	private val catalogRepository: CatalogRepository,
	private val rowGroups: RowGroups,
	private val homeFilter: HomeFilter
) : ViewModel() {

	private val _state = MutableStateFlow(GridState())
	val state: StateFlow<GridState> = _state

	init {
		loadMore()
	}

	/** Also loads the row itself if that has failed before. */
	fun loadMore() {
		viewModelScope.launch {
			_state.update { it.copy(isLoading = true, hasFailed = false) }

			try {
				val row = _state.value.row
				val longerRow = if (row == null) findRow() else loadNextItems(row)
				_state.value = GridState(longerRow, isLoading = false)
			} catch (e: CancellationException) {
				throw e
			} catch (e: Exception) {
				Timber.w(e)
				_state.update { it.copy(isLoading = false, hasFailed = true) }
			}
		}
	}

	private suspend fun findRow(): JoinedRow {
		// if the page before has just loaded the rows, this asks nobody
		val rows = loadEach(pages) { catalogRepository.loadPage(it).last() }.flatten()
		val row = joinRows(rows, defaultRowOrder(rowGroups))
			.find { it.key == rowKey }
			?: throw CatalogUnavailableException()

		// what home does not show is not behind its "show all" either
		if (pages != listOf(CatalogPage.Home)) return row
		return row.copy(items = row.items.filter { homeFilter.reasonAgainst(it, row.group) == null })
	}

	private suspend fun loadNextItems(row: JoinedRow): JoinedRow {
		val parts = loadEach(row.parts.filter { it.nextPage != null }, isOneServer = false) { part ->
			val nextPage = catalogRepository.loadNextRowPage(part)
			part.copy(items = nextPage.items, nextPage = nextPage.nextPage)
		}
		val loadedIds = parts.map(CatalogRow::id).toSet()

		return row.copy(
			items = withoutCopies(row.items + interleave(parts.map { it.items })),
			// a broadcaster that has failed is asked again with the next page
			parts = row.parts.filter { it.nextPage != null && it.id !in loadedIds } +
				parts.filter { it.nextPage != null }
		)
	}
}

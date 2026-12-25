package com.yonn2222.zapp.ui.search

import com.yonn2222.zapp.data.search.SearchFilter
import com.yonn2222.zapp.data.search.SearchOrder
import com.yonn2222.zapp.data.search.SearchRequest
import kotlin.time.Duration.Companion.milliseconds
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch
import timber.log.Timber

private val TYPING_PAUSE = 400.milliseconds

/** @param results null as long as nothing is loaded, their type depends on what is searched */
data class SearchState<R : Any>(
	val request: SearchRequest = SearchRequest(),
	val results: R? = null,
	val isLoading: Boolean = false,
	val hasFailed: Boolean = false
)

/**
 * Searches again after every change of the query or the filter and loads more results on demand.
 *
 * @param showsAllWithoutQuery whether an empty query finds everything instead of nothing
 * @param load gets the results so far and gives them together with the next part, which can grow in several steps
 */
class SearchSession<R : Any>(
	private val scope: CoroutineScope,
	private val standardFilter: StateFlow<SearchFilter>,
	order: StateFlow<SearchOrder>,
	private val showsAllWithoutQuery: Boolean,
	private val load: (request: SearchRequest, previous: R?) -> Flow<R>
) {

	private val query = MutableStateFlow("")
	private val filter = MutableStateFlow(standardFilter.value)

	private val _state = MutableStateFlow(SearchState<R>())
	val state: StateFlow<SearchState<R>> = _state

	private var moreJob: Job? = null

	init {
		scope.launch { standardFilter.drop(1).collect { filter.value = it } }
		scope.launch {
			combine(query, filter, order, ::SearchRequest)
				.distinctUntilChanged()
				.collectLatest(::search)
		}
	}

	fun changeQuery(text: String) {
		query.value = text.trim()
		// a changed filter only counts for this one search
		if (text.isBlank() && !showsAllWithoutQuery) {
			filter.value = standardFilter.value
		}
	}

	fun changeFilter(newFilter: SearchFilter) {
		filter.value = newFilter
	}

	/** Also tries again after an error. */
	fun loadMore() {
		if (!_state.value.isLoading) {
			moreJob = scope.launch { loadNextPart() }
		}
	}

	private suspend fun search(request: SearchRequest) {
		moreJob?.cancel()
		val isTyping = request.query != _state.value.request.query
		val hasRequest = request.query.isNotEmpty() || showsAllWithoutQuery
		_state.value = SearchState(request, isLoading = hasRequest)

		if (hasRequest) {
			if (isTyping) delay(TYPING_PAUSE)
			loadNextPart()
		}
	}

	private suspend fun loadNextPart() {
		val before = _state.value
		_state.value = before.copy(isLoading = true, hasFailed = false)

		val hasFailed = try {
			load(before.request, before.results).collect { _state.value = _state.value.copy(results = it) }
			false
		} catch (e: CancellationException) {
			throw e
		} catch (e: Exception) {
			Timber.w(e, "search failed")
			true
		}
		_state.value = _state.value.copy(isLoading = false, hasFailed = hasFailed)
	}
}

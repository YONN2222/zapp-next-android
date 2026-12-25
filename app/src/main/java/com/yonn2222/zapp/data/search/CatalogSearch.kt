package com.yonn2222.zapp.data.search

import com.yonn2222.zapp.data.catalog.Broadcaster
import com.yonn2222.zapp.data.catalog.CatalogSource
import com.yonn2222.zapp.data.catalog.ChannelFilter
import com.yonn2222.zapp.data.catalog.SearchPage
import com.yonn2222.zapp.data.catalog.SearchResult
import com.yonn2222.zapp.data.catalog.interleave
import com.yonn2222.zapp.data.catalog.loadOrError
import com.yonn2222.zapp.data.catalog.withoutCopies
import java.io.IOException
import kotlin.coroutines.CoroutineContext
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.selects.select
import kotlinx.coroutines.withTimeoutOrNull

private val SOURCE_TIMEOUT = 10.seconds

/** After this time the search shows what is there. */
private val PATIENCE = 3.seconds

/** @param nextPages where the broadcasters go on, those without more results are missing */
data class CatalogResults(val results: List<SearchResult>, val nextPages: Map<Broadcaster, String>)

/** Searches in all broadcasters at once. */
class CatalogSearch(
	private val sources: List<CatalogSource>,
	/** The user can change it at any time, so it is asked again for every loading. */
	private val channelFilter: () -> ChannelFilter,
	/** The answers are large, so they are never parsed on the main thread. */
	private val parsingContext: CoroutineContext = Dispatchers.Default
) {

	/**
	 * Gives the results after a short time and again with every broadcaster that takes longer. One that
	 * fails is left out. If it already had results, the next part asks it again.
	 *
	 * @param previous results so far, the next part is added to them
	 * @throws Exception if all of them fail
	 */
	fun load(request: SearchRequest, previous: CatalogResults? = null): Flow<CatalogResults> = flow {
		coroutineScope {
			val channels = channelFilter()
			val sources = sourcesToAsk(channels, request.filter, previous)
			val waiting = sources.map { source ->
				async { loadOrError(source) { it.broadcaster to loadPage(it, request, previous) } }
			}.toMutableList()
			var results = CatalogResults(
				previous?.results.orEmpty(),
				previous?.nextPages.orEmpty().filterKeys { it in channels.broadcasters }
			)
			var answerCount = 0
			var error: Throwable? = null

			withTimeoutOrNull(PATIENCE) { waiting.awaitAll() }
			while (waiting.isNotEmpty()) {
				val answered = waiting.filter { it.isCompleted }.ifEmpty { listOf(waiting.awaitFirst()) }
				waiting -= answered.toSet()
				val answers = answered.map { it.await() }
				val pages = answers.mapNotNull { it.getOrNull() }
				error = error ?: answers.firstNotNullOfOrNull { it.exceptionOrNull() }

				if (pages.isNotEmpty()) {
					answerCount += pages.size
					results = add(pages, results, request, channels)
					emit(results)
				}
			}

			if (answerCount == 0) {
				error?.let { throw it }
				emit(results)
			}
		}
	}.flowOn(parsingContext)

	private suspend fun <T> List<Deferred<T>>.awaitFirst(): Deferred<T> = select {
		forEach { answer -> answer.onAwait { answer } }
	}

	private fun add(
		pages: List<Pair<Broadcaster, SearchPage>>,
		previous: CatalogResults,
		request: SearchRequest,
		channels: ChannelFilter
	): CatalogResults {
		val nextPages = previous.nextPages.toMutableMap()
		pages.forEach { (broadcaster, page) ->
			if (page.nextPage == null) nextPages.remove(broadcaster) else nextPages[broadcaster] = page.nextPage
		}
		val newResults = interleave(pages.map { it.second.results }).filter { channels.shows(it.item) }

		return CatalogResults(joinResults(request, previous.results, newResults), nextPages)
	}

	private fun sourcesToAsk(
		channels: ChannelFilter,
		filter: SearchFilter,
		previous: CatalogResults?
	): List<CatalogSource> {
		val broadcasters = channels.broadcasters.filter { broadcaster ->
			if (previous == null) {
				filter.broadcasters.isEmpty() || broadcaster.key in filter.broadcasters
			} else {
				broadcaster in previous.nextPages
			}
		}

		return broadcasters.mapNotNull { broadcaster -> sources.find { it.broadcaster == broadcaster } }
	}

	private suspend fun loadPage(
		source: CatalogSource,
		request: SearchRequest,
		previous: CatalogResults?
	): SearchPage {
		return withTimeoutOrNull(SOURCE_TIMEOUT) {
			val pageKey = previous?.nextPages?.get(source.broadcaster)
			source.search(request.query, request.filter.onlyWithSubtitles, pageKey)
		} ?: throw IOException("${source.broadcaster} takes too long.")
	}

	private fun joinResults(
		request: SearchRequest,
		previous: List<SearchResult>,
		newResults: List<SearchResult>
	): List<SearchResult> {
		val fittingResults = newResults.filter { request.filter.allowsLength(it.item.durationSeconds) }
		// the results that are already on the screen keep their place
		val allResults = previous + when (request.order) {
			SearchOrder.Relevance -> fittingResults.sortedBy { relevance(request.query, it.item) }
			else -> fittingResults
		}
		val resultsById = allResults.associateBy { it.item.libraryId }

		return withoutCopies(allResults.map { it.item })
			.map { resultsById.getValue(it.libraryId) }
			.inOrder(request.order)
	}
}

/** The broadcasters can not sort, so only what is already loaded is sorted. Unknown values come last. */
private fun List<SearchResult>.inOrder(order: SearchOrder): List<SearchResult> = when (order) {
	SearchOrder.Relevance -> this
	SearchOrder.Newest -> sortedByDescending { it.publishedAt?.millis ?: Long.MIN_VALUE }
	SearchOrder.Shortest -> sortedBy { it.item.durationSeconds ?: Int.MAX_VALUE }
	SearchOrder.Longest -> sortedByDescending { it.item.durationSeconds ?: 0 }
}

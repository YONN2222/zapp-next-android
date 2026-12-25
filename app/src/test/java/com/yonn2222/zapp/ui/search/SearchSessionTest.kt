package com.yonn2222.zapp.ui.search

import com.yonn2222.zapp.data.search.SearchFilter
import com.yonn2222.zapp.data.search.SearchOrder
import com.yonn2222.zapp.data.search.SearchRequest
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException
import kotlin.time.Duration.Companion.seconds

/** Longer than the pause while typing, in milliseconds. */
private const val LONG = 1_000L

@OptIn(ExperimentalCoroutinesApi::class)
class SearchSessionTest {

	private val standardFilter = MutableStateFlow(SearchFilter(minMinutes = 10))
	private val order = MutableStateFlow(SearchOrder.Relevance)
	private val requests = mutableListOf<SearchRequest>()

	private fun TestScope.session(
		showsAllWithoutQuery: Boolean = false,
		load: suspend (SearchRequest, List<String>?) -> List<String> = { request, previous ->
			previous.orEmpty() + "${request.query} ${previous.orEmpty().size}"
		}
	) = SearchSession(backgroundScope, standardFilter, order, showsAllWithoutQuery) { request, previous: List<String>? ->
		requests += request
		flow { emit(load(request, previous)) }
	}

	@Test
	fun typingOnlySearchesAfterAPause() = runTest {
		val session = session()

		for (text in listOf("t", "ta", "tat", " tatort ")) {
			session.changeQuery(text)
			advanceTimeBy(100)
		}
		advanceTimeBy(LONG)

		assertEquals(listOf("tatort"), requests.map { it.query })
		assertEquals(listOf("tatort 0"), session.state.value.results)
	}

	@Test
	fun emptyQueryFindsNothingOrEverything() = runTest {
		session()
		advanceTimeBy(LONG)
		assertTrue(requests.isEmpty())

		val session = session(showsAllWithoutQuery = true)
		advanceTimeBy(LONG)
		assertEquals(listOf(" 0"), session.state.value.results)
	}

	@Test
	fun nextPartIsAddedAndLoadedOnce() = runTest {
		val session = session()
		session.changeQuery("a")
		advanceTimeBy(LONG)

		session.loadMore()
		advanceTimeBy(LONG)

		assertEquals(listOf("a 0", "a 1"), session.state.value.results)
	}

	@Test
	fun errorKeepsTheResultsAndCanBeTriedAgain() = runTest {
		var fails = false
		val session = session { _, previous ->
			if (fails) throw IOException() else previous.orEmpty() + "x"
		}
		session.changeQuery("a")
		advanceTimeBy(LONG)

		fails = true
		session.loadMore()
		advanceTimeBy(LONG)
		assertEquals(listOf("x"), session.state.value.results)
		assertTrue(session.state.value.hasFailed)

		fails = false
		session.loadMore()
		advanceTimeBy(LONG)
		assertEquals(listOf("x", "x"), session.state.value.results)
		assertFalse(session.state.value.hasFailed)
	}

	/** The page sends its query again when the user comes back from a result. */
	@Test
	fun lateResultsArriveWhileAnotherPageIsOpen() = runTest {
		var searches = 0
		val session = SearchSession(backgroundScope, standardFilter, order, showsAllWithoutQuery = false) { _, _: List<String>? ->
			searches++
			flow {
				emit(emptyList())
				delay(5.seconds)
				emit(listOf("late"))
				delay(5.seconds)
			}
		}
		session.changeQuery("a")
		advanceTimeBy(LONG)
		assertEquals(emptyList<String>(), session.state.value.results)
		// the ring stays, nobody says that nothing was found
		assertTrue(session.state.value.isLoading)

		session.changeQuery("a")
		advanceTimeBy(5.seconds)
		assertEquals(listOf("late"), session.state.value.results)
		assertTrue(session.state.value.isLoading)

		advanceTimeBy(5.seconds)
		assertFalse(session.state.value.isLoading)
		assertEquals(1, searches)
	}

	@Test
	fun newQueryStopsTheOldOne() = runTest {
		val session = session { request, _ -> if (request.query == "slow") awaitCancellation() else listOf(request.query) }
		session.changeQuery("slow")
		advanceTimeBy(LONG)

		session.changeQuery("fast")
		advanceTimeBy(LONG)

		assertEquals(listOf("fast"), session.state.value.results)
	}

	@Test
	fun removedFilterComesBackWithTheNextSearch() = runTest {
		val session = session()
		session.changeQuery("a")
		session.changeFilter(SearchFilter())
		advanceTimeBy(LONG)
		assertEquals(SearchFilter(), session.state.value.request.filter)

		session.changeQuery("")
		session.changeQuery("b")
		advanceTimeBy(LONG)

		assertEquals(standardFilter.value, session.state.value.request.filter)
	}
}

package com.yonn2222.zapp.data.search

import com.yonn2222.zapp.data.catalog.Broadcaster
import com.yonn2222.zapp.data.catalog.CatalogItem
import com.yonn2222.zapp.data.catalog.CatalogItemKind
import com.yonn2222.zapp.data.catalog.ChannelFilter
import com.yonn2222.zapp.data.catalog.FakeCatalogSource
import com.yonn2222.zapp.data.catalog.SearchResult
import com.yonn2222.zapp.data.catalog.everyChannel
import com.yonn2222.zapp.data.catalog.testChannelTable
import com.yonn2222.zapp.data.settings.EntryOrder
import java.io.IOException
import kotlin.coroutines.EmptyCoroutineContext
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.last
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runTest
import org.joda.time.DateTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class CatalogSearchTest {

	private val ard = FakeCatalogSource(Broadcaster.Ard)
	private val zdf = FakeCatalogSource(Broadcaster.Zdf)
	private val srf = FakeCatalogSource(Broadcaster.Srf)
	// the time of tests only passes by itself on their own thread
	private var channelFilter = everyChannel
	private val search = CatalogSearch(listOf(ard, zdf), { channelFilter }, EmptyCoroutineContext)
	private val request = SearchRequest("tatort")

	@Test
	fun broadcastersTakeTurnsAndNextPagesFollowBehind() = runTest {
		ard.searchPages = listOf(results(ard.item("a"), ard.item("b")), results(ard.item("c")))
		zdf.searchPages = listOf(results(zdf.item("a")))

		val first = search.loadAll(request)
		val second = search.loadAll(request, first)

		assertEquals(listOf("ard:a", "zdf:a", "ard:b"), ids(first))
		assertEquals(listOf("ard:a", "zdf:a", "ard:b", "ard:c"), ids(second))
		assertEquals(emptyMap<Broadcaster, String>(), second.nextPages)
	}

	@Test
	fun failingBroadcasterIsAskedAgainWithTheNextPart() = runTest {
		ard.searchPages = listOf(results(ard.item("a")), results(ard.item("b")))
		zdf.searchPages = listOf(results(zdf.item("a")), results(zdf.item("b")))
		val first = search.loadAll(request)

		zdf.error = IOException()
		val second = search.loadAll(request, first)
		zdf.error = null
		val third = search.loadAll(request, second)

		assertEquals(listOf("ard:a", "zdf:a", "ard:b"), ids(second))
		assertEquals(listOf("ard:a", "zdf:a", "ard:b", "zdf:b"), ids(third))
	}

	@Test
	fun slowBroadcasterDoesNotStopTheOthersButTwoAreAnError() {
		zdf.neverAnswers = true
		ard.searchPages = listOf(results(ard.item("a")))
		runTest { assertEquals(listOf("ard:a"), ids(search.loadAll(request))) }

		ard.neverAnswers = true
		assertThrows(IOException::class.java) { runTest { search.loadAll(request) } }
	}

	@Test
	fun otherBroadcastersAreNotAsked() = runTest {
		zdf.searchPages = listOf(results(zdf.item("a")))

		search.loadAll(request.copy(filter = SearchFilter(broadcasters = setOf("zdf"))))

		assertEquals(null, ard.lastQuery)
		assertEquals("tatort", zdf.lastQuery)
	}

	@Test
	fun lengthOnlyCountsForVideos() = runTest {
		val series = zdf.item("series").copy(kind = CatalogItemKind.Series)
		zdf.searchPages = listOf(results(zdf.item("short", 9), zdf.item("fits", 10), zdf.item("long", 61), series))

		val found = search.loadAll(request.copy(filter = SearchFilter(minMinutes = 10, maxMinutes = 60)))

		assertEquals(listOf("zdf:fits", "zdf:series"), ids(found))
	}

	/** The first results for "maus" on 24 December 2026, in the order of the broadcasters. */
	@Test
	fun showsWithTheQueryInTheirNameComeFirst() = runTest {
		ard.searchPages = listOf(
			results(
				ard.show("Die Maus"),
				ard.show("Lernen fürs Leben", "Die Rockies"),
				ard.show("Die Sendung mit der Maus"),
				ard.show("Twist"),
				ard.show("Lach- und Sachgeschichten", "Die Sendung mit der Maus"),
				ard.show("Maus")
			),
			results(ard.show("Raus aus der Krise"), ard.show("Die große Maus-Show"))
		)
		zdf.searchPages = listOf(
			results(
				zdf.show("Das Haus der Wissenschaft"),
				zdf.show("Servus Kasperl - Kasperl & Co.: Die Mausefalle"),
				zdf.show("Blackout: Halchter ist vorbereitet"),
				zdf.show("Maus und Mäuse")
			)
		)
		val request = SearchRequest("Maus")
		val first = search.loadAll(request)
		val firstTitles = listOf(
			"Maus",
			"Maus und Mäuse",
			"Die Maus",
			"Die Sendung mit der Maus",
			"Lach- und Sachgeschichten",
			"Servus Kasperl - Kasperl & Co.: Die Mausefalle",
			"Das Haus der Wissenschaft",
			"Lernen fürs Leben",
			"Blackout: Halchter ist vorbereitet",
			"Twist"
		)

		assertEquals(firstTitles, titles(first))
		// nothing moves on the screen when more is loaded
		assertEquals(firstTitles + listOf("Die große Maus-Show", "Raus aus der Krise"), titles(search.loadAll(request, first)))
	}

	@Test
	fun severalWordsAccentsAndCaseAreCompared() {
		fun relevanceOf(title: String) = relevance("kleine löwen", ard.show(title))

		assertEquals(0, relevanceOf("KLEINE LÖWEN"))
		assertEquals(relevanceOf("Zwei kleine Lowen"), relevanceOf("Löwen, ganz kleine"))
		assertEquals(relevanceOf("Kleine Löwenkinder"), relevanceOf("Kleinere Löwen"))
		assertEquals(true, relevanceOf("Kleine Löwenkinder") < relevanceOf("Kleine Tiger"))
	}

	@Test
	fun orderAlsoAppliesToLaterPages() = runTest {
		val old = SearchResult(ard.item("old", 20), DateTime.parse("2020-01-01"))
		val new = SearchResult(ard.item("new", 5), DateTime.parse("2026-01-01"))
		val undated = SearchResult(ard.item("undated"))
		ard.searchPages = listOf(listOf(undated, old), listOf(new))

		suspend fun idsOf(order: SearchOrder): List<String> {
			val orderedRequest = request.copy(order = order)
			return ids(search.loadAll(orderedRequest, search.loadAll(orderedRequest)))
		}

		assertEquals(listOf("ard:undated", "ard:old", "ard:new"), idsOf(SearchOrder.Relevance))
		assertEquals(listOf("ard:new", "ard:old", "ard:undated"), idsOf(SearchOrder.Newest))
		assertEquals(listOf("ard:new", "ard:old", "ard:undated"), idsOf(SearchOrder.Shortest))
		assertEquals(listOf("ard:old", "ard:new", "ard:undated"), idsOf(SearchOrder.Longest))
	}

	@Test
	fun showOfALaterPageAppearsOnce() = runTest {
		ard.searchPages = listOf(results(ard.item("a")), results(ard.item("a"), ard.item("b")))

		assertEquals(listOf("ard:a", "ard:b"), ids(search.loadAll(request, search.loadAll(request))))
	}

	@Test
	fun switchedOffChannelsAreNotFound() = runTest {
		ard.searchPages = listOf(results(ard.item("a").copy(channel = "ZDF"), ard.item("b")), results(ard.item("c")))
		zdf.searchPages = listOf(results(zdf.item("a")), results(zdf.item("b")))
		channelFilter = ChannelFilter(testChannelTable, EntryOrder(hiddenKeys = setOf("zdf")))

		assertEquals(listOf("ard:b"), ids(search.loadAll(request)))
		assertEquals(null, zdf.lastQuery)

		// the search is still open while the ZDF is switched off, its next page would never come
		channelFilter = everyChannel
		val first = search.loadAll(request)
		channelFilter = ChannelFilter(testChannelTable, EntryOrder(hiddenKeys = setOf("zdf")))
		assertEquals(emptyMap<Broadcaster, String>(), search.loadAll(request, first).nextPages)
	}

	@Test
	fun lateBroadcasterIsAddedAtTheEnd() = runTest {
		ard.searchPages = listOf(results(ard.show("Twist"), ard.show("Tatort")))
		zdf.searchPages = listOf(results(zdf.show("Lernen"), zdf.show("Mein Tatort")))
		zdf.searchTime = 5.seconds
		srf.neverAnswers = true

		val steps = steps(CatalogSearch(listOf(ard, srf, zdf), { everyChannel }, EmptyCoroutineContext))

		val first = listOf("Tatort", "Twist")
		assertEquals(listOf(3_000L to first, 5_000L to first + listOf("Mein Tatort", "Lernen")), steps)
		// the last one is given up without an error
		assertEquals(10_000L, currentTime)
	}

	@Test
	fun allThatAnswerInTimeAreSortedTogether() = runTest {
		ard.searchPages = listOf(results(ard.show("Twist")))
		zdf.searchPages = listOf(results(zdf.show("Tatort")))
		zdf.searchTime = 2.seconds

		assertEquals(listOf(2_000L to listOf("Tatort", "Twist")), steps(search))
	}

	@Test
	fun firstResultsAreShownAtOnceWhenNothingWasThereInTime() = runTest {
		zdf.searchPages = listOf(results(zdf.show("Tatort")))
		zdf.searchTime = 4.seconds

		assertEquals(listOf(3_000L to emptyList(), 4_000L to listOf("Tatort")), steps(search))

		ard.neverAnswers = true
		assertEquals(listOf(8_000L to listOf("Tatort")), steps(search))
	}

	/** What is shown and when, in milliseconds. */
	private suspend fun TestScope.steps(search: CatalogSearch): List<Pair<Long, List<String>>> {
		return search.load(request).map { currentTime to titles(it) }.toList()
	}

	private suspend fun CatalogSearch.loadAll(request: SearchRequest, previous: CatalogResults? = null): CatalogResults {
		return load(request, previous).last()
	}

	private fun FakeCatalogSource.item(id: String, minutes: Int) = item(id).copy(durationSeconds = minutes * 60)

	private fun FakeCatalogSource.show(title: String, subtitle: String? = null) =
		item(title).copy(title = title, subtitle = subtitle)

	private fun titles(results: CatalogResults) = results.results.map { it.item.title }

	private fun results(vararg items: CatalogItem) = items.map { SearchResult(it) }

	private fun ids(results: CatalogResults) = results.results.map { it.item.libraryId }
}

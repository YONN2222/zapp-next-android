package com.yonn2222.zapp.data.search

import android.app.Application
import com.google.gson.Gson
import com.google.gson.JsonObject
import com.yonn2222.zapp.data.catalog.ChannelFilter
import com.yonn2222.zapp.data.catalog.everyChannel
import com.yonn2222.zapp.data.catalog.testChannelTable
import com.yonn2222.zapp.data.library.MediathekShow
import com.yonn2222.zapp.data.search.api.IMediathekApiService
import com.yonn2222.zapp.data.search.api.request.QueryRequest
import com.yonn2222.zapp.data.search.api.result.MediathekAnswer
import com.yonn2222.zapp.data.search.api.result.MediathekAnswerResult
import com.yonn2222.zapp.data.search.api.result.QueryInfoResult
import com.yonn2222.zapp.data.settings.EntryOrder
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class)
class MediathekSearchTest {

	/** What is really sent. */
	private val requests = mutableListOf<JsonObject>()
	private var answers = emptyList<List<MediathekShow>>()
	private var channelFilter = everyChannel

	private val api = object : IMediathekApiService {
		override suspend fun listShows(queryRequest: QueryRequest): MediathekAnswer {
			requests += Gson().toJsonTree(queryRequest).asJsonObject
			val shows = answers.getOrElse(requests.size - 1) { emptyList() }
			return MediathekAnswer(result = MediathekAnswerResult(shows, QueryInfoResult(99)))
		}
	}
	private val search = MediathekSearch(api) { channelFilter }

	@Test
	fun filterAndOrderAreSent() = runTest {
		val filter = SearchFilter(setOf("ZDF", "3Sat"), minMinutes = 10, maxMinutes = 60)

		search.load(SearchRequest("tatort", filter, SearchOrder.Shortest))

		val request = requests.single()
		assertEquals(600, request["duration_min"].asInt)
		assertEquals(3600, request["duration_max"].asInt)
		assertEquals("duration", request["sortBy"].asString)
		assertEquals("asc", request["sortOrder"].asString)
		assertEquals(
			listOf("tatort", "ZDF", "3Sat"),
			request["queries"].asJsonArray.map { it.asJsonObject["query"].asString }
		)
	}

	@Test
	fun switchedOffChannelsAreNotSearched() = runTest {
		channelFilter = ChannelFilter(testChannelTable, EntryOrder(hiddenKeys = setOf("zdf")), setOf("wdr"))

		search.load(SearchRequest(""))
		val channels = requests.single()["queries"].asJsonArray.map { it.asJsonObject["query"].asString }
		assertEquals(emptyList<String>(), channels.filter { it in listOf("ZDF", "ZDFneo", "3Sat", "KiKA", "WDR") })
		assertTrue("ARD" in channels && "SRF" in channels)

		// without a channel the server would search in all of them
		val nothing = search.load(SearchRequest("", SearchFilter(setOf("ZDF"))))
		assertEquals(0, nothing.shows.size)
		assertEquals(1, requests.size)
	}

	@Test
	fun relevanceNeedsAQuery() = runTest {
		search.load(SearchRequest("tatort"))
		search.load(SearchRequest(""))

		assertTrue(requests[0]["future"].asBoolean)
		assertFalse(requests[1]["future"].asBoolean)
		assertFalse(requests[0].has("sortBy"))
		assertEquals("timestamp", requests[1]["sortBy"].asString)
	}

	@Test
	fun nextPartStartsBehindAllShowsOfTheServer() = runTest {
		val request = SearchRequest("a", SearchFilter(onlyWithSubtitles = true))
		answers = listOf(List(30) { show(it, hasSubtitle = it < 2) }, listOf(show(1), show(30)))

		val first = search.load(request)
		val second = search.load(request, first)

		assertEquals(listOf("0", "1"), first.shows.map { it.apiId })
		assertEquals(30, requests[1]["offset"].asInt)
		assertEquals(listOf("0", "1", "30"), second.shows.map { it.apiId })
		assertEquals(null, second.nextOffset)
	}

	private fun show(id: Int, hasSubtitle: Boolean = true) = MediathekShow(
		apiId = "$id",
		title = "Show $id",
		channel = "ZDF",
		videoUrl = "https://example.com/video.mp4",
		subtitleUrl = if (hasSubtitle) "https://example.com/subtitle.xml" else ""
	)
}

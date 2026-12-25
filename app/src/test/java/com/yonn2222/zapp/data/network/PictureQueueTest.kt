package com.yonn2222.zapp.data.network

import com.yonn2222.zapp.data.catalog.FakeAnswer
import com.yonn2222.zapp.data.catalog.fakeHttpClient
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import okhttp3.Request
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PictureQueueTest {

	/** Names and start times of the requests. */
	private val started = mutableListOf<Pair<String, Long>>()

	private var pause = ""

	private fun TestScope.queue() = PictureQueue(rests())

	private fun TestScope.rests() = ServerRests { currentTime }

	private suspend fun TestScope.answerAfterASecond(name: String): String {
		started += name to currentTime
		delay(1000)
		return name
	}

	@Test
	fun fourAtATimeAndWhatIsOnTheScreenFirst() = runTest {
		val queue = queue()
		suspend fun load(name: String, isAhead: Boolean) = queue.load("a", isAhead) { answerAfterASecond(name) }

		(1..6).map { async { load("ahead $it", isAhead = true) } }.also { runCurrent() }
		listOf(async { load("visible", isAhead = false) }, async { queue.load("b", true) { answerAfterASecond("other server") } })
			.awaitAll()

		assertEquals(List(5) { 0L }, started.take(5).map { it.second })
		assertEquals("other server", started[4].first)
		assertEquals("visible" to 1000L, started[5])
	}

	@Test
	fun theStrictServerGetsTwelvePicturesAndThenThreePerSecond() = runTest {
		val queue = queue()
		suspend fun load(host: String) = queue.load(host, false) { started += host to currentTime }

		(1..18).flatMap { listOf(async { load("www.zdf.de") }, async { load("other") }) }.awaitAll()

		val strict = started.filter { it.first == "www.zdf.de" }.map { it.second }
		assertEquals(List(12) { 0L } + listOf(333L, 666L, 999L, 1332L, 1665L, 1998L), strict)
		assertEquals(List(18) { 0L }, started.filter { it.first == "other" }.map { it.second })
	}

	@Test
	fun waitingPictureIsDroppedButARunningOneIsFinished() = runTest {
		val queue = queue()
		val finished = CompletableDeferred<Unit>()
		val running = launch { queue.load("a", false) { answerAfterASecond("1").also { finished.complete(Unit) } } }
		repeat(3) { launch { queue.load("a", false) { answerAfterASecond("other") } } }
		runCurrent()
		val waiting = launch { queue.load("a", false) { answerAfterASecond("nobody") } }
		runCurrent()

		running.cancel()
		waiting.cancel()
		finished.await()
		queue.load("a", false) { answerAfterASecond("last") }

		assertTrue(started.none { it.first == "nobody" })
	}

	@Test
	fun refusingServerGetsLongerPausesAndThenOneRequestAtATime() = runTest {
		val rests = rests()
		val queue = PictureQueue(rests)
		val pictures = (1..6).map { number ->
			async {
				queue.load("a", false) {
					answerAfterASecond("$number")
					// the first four requests and the next one
					if (started.last().second < 20_000) refuse(rests)
				}
			}
		}
		pictures.awaitAll()

		// all four are refused after 1 s, so it rests for 15 s, and after the next refusal for 180 s
		assertEquals(listOf(0L, 0L, 0L, 0L, 16_000L, 197_000L, 198_000L, 199_000L), started.take(8).map { it.second })
	}

	@Test
	fun givesUpAfterFiveAttemptsAndWaitsAsLongAsTheServerSays() = runTest {
		pause = "200"
		val rests = rests()
		val result = runCatching { PictureQueue(rests).load("a", false) { started += "" to currentTime; refuse(rests) } }

		assertTrue(result.exceptionOrNull() is TooManyRequestsException)
		assertEquals((0L until 5L).map { it * 200_000 }, started.map { it.second })
	}

	@Test
	fun picturesWaitWhenAnythingElseOfTheirServerIsRefused() = runTest {
		val rests = rests()
		runCatching { refuse(rests) }

		PictureQueue(rests).load("a", false) { answerAfterASecond("picture") }

		assertEquals(listOf("picture" to 15_000L), started)
	}

	/** What the client of the app does when the server "a" answers with 429. */
	private fun refuse(rests: ServerRests): Nothing {
		val client = fakeHttpClient { FakeAnswer(429, retryAfter = pause) }.withRests(rests)
		client.newCall(Request.Builder().url("https://a/").build()).execute().close()
		throw TooManyRequestsException()
	}
}

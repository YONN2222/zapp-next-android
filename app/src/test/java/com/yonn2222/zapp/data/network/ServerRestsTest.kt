package com.yonn2222.zapp.data.network

import com.yonn2222.zapp.data.catalog.FakeAnswer
import com.yonn2222.zapp.data.catalog.fakeHttpClient
import com.yonn2222.zapp.data.sync.syncClient
import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds
import okhttp3.Headers.Companion.headersOf
import okhttp3.Interceptor
import okhttp3.OkHttpClient
import okhttp3.Request
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Date

/** The app asks through these rests, like in the real client. */
fun OkHttpClient.withRests(rests: ServerRests): OkHttpClient {
	val interceptor: Interceptor = rests
	return newBuilder().apply { interceptors().add(0, interceptor) }.build()
}

class ServerRestsTest {

	private var now = 1_000_000L
	private val rests = ServerRests { now }
	private val requests = mutableListOf<String>()
	private var answer: (Request) -> FakeAnswer = { FakeAnswer(429) }
	private val client = fakeHttpClient { request ->
		requests += request.url.host
		answer(request)
	}.withRests(rests)

	@Test
	fun refusingServerIsNotAskedUntilTheRestIsOver() {
		assertEquals(429, ask("zdf"))
		assertRestsFor(15.seconds, "zdf")

		assertEquals(429, ask("zdf"))
		assertRestsFor(180.seconds, "zdf")

		answer = { FakeAnswer(200) }
		assertEquals(200, ask("zdf"))
		assertEquals(200, ask("zdf"))
	}

	@Test
	fun videosAndDownloadsOfOtherServersGoOn() {
		answer = { FakeAnswer(if (it.url.host == "zdf") 429 else 200) }
		ask("zdf")

		assertEquals(200, ask("videos"))
		assertEquals(200, ask("videos"))
	}

	@Test
	fun theServerSaysHowLong() {
		answer = { FakeAnswer(429, retryAfter = "600") }
		ask("seconds")
		assertRestsFor(600.seconds, "seconds")

		val inTenMinutes = headersOf().newBuilder().set("Date", Date(System.currentTimeMillis() + 10.minutes.inWholeMilliseconds)).build()
		answer = { FakeAnswer(429, retryAfter = inTenMinutes["Date"]!!) }
		ask("date")
		assertTrue(rests.millisLeft("date") in 590_000..600_000)

		// never shorter than without it
		answer = { FakeAnswer(429, retryAfter = "1") }
		ask("short")
		assertRestsFor(15.seconds, "short")
	}

	@Test
	fun requestsThatAreRefusedTogetherAreOneRefusal() {
		answer = {
			// the second one is sent and refused before the first one has its answer
			if (requests.size == 1) ask("zdf")
			FakeAnswer(429)
		}
		ask("zdf")

		assertEquals(2, requests.size)
		assertRestsFor(15.seconds, "zdf")
	}

	@Test
	fun theServerOfTheUserIsAlwaysAsked() {
		val client = syncClient(client)

		repeat(2) { client.newCall(Request.Builder().url("https://cloud/").build()).execute().close() }

		assertEquals(2, requests.size)
	}

	@Test
	fun pauseIsReadAsSecondsOrDate() {
		assertEquals(7.seconds, retryAfter("7"))
		assertEquals(Duration.ZERO, retryAfter("Wed, 21 Oct 2015 07:28:00 GMT"))
		assertEquals(null, retryAfter("soon"))
	}

	private fun ask(host: String): Int {
		return client.newCall(Request.Builder().url("https://$host/").build()).execute().use { it.code }
	}

	/** Afterwards the time is over. */
	private fun assertRestsFor(duration: Duration, host: String) {
		val sent = requests.size
		now += duration.inWholeMilliseconds - 1
		assertThrows(TooManyRequestsException::class.java) { ask(host) }
		assertEquals(sent, requests.size)

		now++
		assertEquals(0, rests.millisLeft(host))
	}
}

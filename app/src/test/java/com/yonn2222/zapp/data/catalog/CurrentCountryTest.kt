package com.yonn2222.zapp.data.catalog

import com.yonn2222.zapp.data.settings.Setting
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

private const val HOUR = 3_600_000L

class CurrentCountryTest {

	private val recorded = catalogFixture("arte/arte-player-live")
	private var answer = FakeAnswer(200, recorded)
	private var requests = 0
	private var currentMillis = 100 * HOUR
	private var network = "wifi"
	private var stored = KnownCountry()

	/** Like after a new start of the app. */
	private suspend fun find(): String? = CurrentCountry(
		fakeHttpClient { requests++; answer }, Setting(KnownCountry(), { stored }) { stored = it }, { network }
	) { currentMillis }.find()

	@Test
	fun theAnswerIsKeptForADay() = runBlocking {
		assertEquals("DE", find())
		currentMillis += 23 * HOUR
		assertEquals("DE", find())
		assertEquals(1, requests)

		currentMillis += 2 * HOUR
		answer = FakeAnswer(200, recorded.replace("\"DE\"", "\"at\""))
		assertEquals("AT", find())
	}

	@Test
	fun anotherNetworkIsAskedAgainButNotWithinAnHour() = runBlocking {
		find()
		network = "vpn"
		answer = FakeAnswer(200, recorded.replace("\"DE\"", "\"FR\""))
		assertEquals("DE", find())

		currentMillis += HOUR
		assertEquals("FR", find())
		assertEquals(2, requests)
	}

	@Test
	fun afterARefusalNobodyIsAskedForAnHour() = runBlocking {
		answer = FakeAnswer(429)
		assertNull(find())
		currentMillis += HOUR - 1
		assertNull(find())
		assertEquals(1, requests)

		currentMillis += 1
		answer = FakeAnswer(200, "not json")
		assertNull(find())
		assertEquals(2, requests)
	}

	@Test
	fun withoutANetworkNothingIsRemembered() = runBlocking {
		network = ""
		answer = FakeAnswer(500)
		assertNull(find())

		network = "wifi"
		answer = FakeAnswer(200, recorded)
		assertEquals("DE", find())
	}
}

package com.yonn2222.zapp.data.usage

import android.app.Application
import androidx.test.core.app.ApplicationProvider
import com.google.gson.JsonArray
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import com.yonn2222.zapp.data.catalog.FakeAnswer
import com.yonn2222.zapp.data.catalog.fakeHttpClient
import com.yonn2222.zapp.data.profiles.ActiveProfile
import com.yonn2222.zapp.data.settings.AppSettings
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import okio.Buffer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class)
class UsageNumbersTest {

	private val context = ApplicationProvider.getApplicationContext<Application>()
	private val settings = AppSettings(context, ActiveProfile(context))
	private val requests = LinkedBlockingQueue<Pair<String, JsonArray>>()

	private val httpClient = fakeHttpClient { request ->
		val body = Buffer().also { request.body!!.writeTo(it) }.readUtf8()
		requests += request.url.toString() to JsonParser.parseString(body).asJsonArray
		FakeAnswer(200, "{}")
	}

	private fun usageNumbers(serverUrl: String = "https://umami.test", websiteId: String = "website") =
		UsageNumbers(httpClient, settings, CoroutineScope(Dispatchers.Unconfined), "mobile", serverUrl, websiteId)

	@Test
	fun nothingIsSentWithoutConsent() {
		val usageNumbers = usageNumbers()

		usageNumbers.count(UsageEvent.AppStarted)
		settings.sendsUsageNumbers.set(true)
		usageNumbers.sendWaitingEvents()

		assertNoRequest()
	}

	@Test
	fun nothingIsAskedOrSentWithoutServer() {
		settings.sendsUsageNumbers.set(true)

		listOf(usageNumbers(serverUrl = ""), usageNumbers(websiteId = "")).forEach { usageNumbers ->
			usageNumbers.countPage("home")
			usageNumbers.sendWaitingEvents()

			assertFalse(usageNumbers.shouldAsk())
			assertFalse(usageNumbers.isAvailable)
		}
		assertNoRequest()
	}

	@Test
	fun switchingOffForgetsWaitingEvents() {
		settings.sendsUsageNumbers.set(true)
		val usageNumbers = usageNumbers()
		usageNumbers.countPage("home")

		settings.sendsUsageNumbers.set(false)
		settings.sendsUsageNumbers.set(true)
		usageNumbers.sendWaitingEvents()

		assertNoRequest()
	}

	@Test
	fun eventsOnlyHaveTheAllowedFields() {
		settings.sendsUsageNumbers.set(true)
		val usageNumbers = usageNumbers()

		usageNumbers.count(UsageEvent.AppStarted)
		usageNumbers.countPage("details/{\"title\":\"Tatort\"}")
		usageNumbers.countPage("customize_home")
		UsageEvent.entries.forEach(usageNumbers::count)
		usageNumbers.sendWaitingEvents()

		val (address, events) = requests.poll(5, TimeUnit.SECONDS)!!
		val payloads = events.map { it.asJsonObject.getAsJsonObject("payload") }
		assertEquals("https://umami.test/api/batch", address)
		assertEquals(setOf("event"), events.map { it.asJsonObject["type"].asString }.toSet())
		assertEquals(
			setOf("website", "hostname", "language", "os", "device", "ip", "url", "name", "data"),
			payloads.flatMap(JsonObject::keySet).toSet()
		)
		assertEquals(setOf("app_version", "system_version"), payloads.first().getAsJsonObject("data").keySet())
		assertEquals(setOf("127.0.0.1"), payloads.map { it["ip"].asString }.toSet())
		assertEquals("/details", payloads[1]["url"].asString)
		assertEquals(
			listOf("app_start", "download_started", "sleep_timer", "own_row_saved"),
			payloads.drop(2).map { it["name"].asString }
		)
		assertFalse("Tatort" in events.toString())
	}

	@Test
	fun fullQueueIsSentAtOnce() {
		settings.sendsUsageNumbers.set(true)
		val usageNumbers = usageNumbers()

		repeat(51) { usageNumbers.countPage("home") }

		assertEquals(50, requests.poll(5, TimeUnit.SECONDS)!!.second.size())
		assertNoRequest()
	}

	@Test
	fun closedQuestionIsAskedOnceMore() {
		usageNumbers().closeQuestion()
		assertTrue(usageNumbers().shouldAsk())

		usageNumbers().closeQuestion()
		assertFalse(usageNumbers().shouldAsk())
		assertFalse(settings.sendsUsageNumbers.value.value)
	}

	@Test
	fun answeredQuestionIsNeverAskedAgain() {
		assertTrue(usageNumbers().shouldAsk())

		usageNumbers().answerQuestion(isAllowed = false)

		assertFalse(usageNumbers().shouldAsk())
		assertFalse(settings.sendsUsageNumbers.value.value)
	}

	private fun assertNoRequest() = assertNull(requests.poll(200, TimeUnit.MILLISECONDS))
}

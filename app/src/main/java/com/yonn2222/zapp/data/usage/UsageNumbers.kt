package com.yonn2222.zapp.data.usage

import android.content.Context
import android.content.res.Configuration
import android.os.Build
import com.google.gson.Gson
import com.yonn2222.zapp.BuildConfig
import com.yonn2222.zapp.data.network.loadText
import com.yonn2222.zapp.data.settings.AppSettings
import java.io.IOException
import java.util.Locale
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import timber.log.Timber

private const val MAX_EVENTS = 50
private const val MAX_QUESTIONS = 2

/** What is counted besides opened pages, with the same names on iOS. Only the name is sent, never what it was used for. */
enum class UsageEvent(val key: String) {
	AppStarted("app_start"),
	DownloadStarted("download_started"),
	SleepTimerStarted("sleep_timer"),
	OwnRowSaved("own_row_saved")
}

/** Kinds of pages that are counted, by the first part of their route. */
private val COUNTED_PAGES = setOf("home", "category", "grid", "details", "live", "search", "my_list", "settings", "classic")

private const val MIN_TABLET_WIDTH = 600

/** In the words of Umami. */
fun kindOfDevice(context: Context): String {
	val configuration = context.resources.configuration
	val mode = configuration.uiMode and Configuration.UI_MODE_TYPE_MASK

	return when {
		mode == Configuration.UI_MODE_TYPE_TELEVISION -> "smarttv"
		configuration.smallestScreenWidthDp >= MIN_TABLET_WIDTH -> "tablet"
		else -> "mobile"
	}
}

/**
 * Counts how the app is used and sends the numbers to an Umami server, if the user allows it.
 *
 * @param device see [kindOfDevice]
 * @param serverUrl empty in builds without a server, which never ask and never send
 */
class UsageNumbers(
	private val httpClient: OkHttpClient,
	private val settings: AppSettings,
	private val scope: CoroutineScope,
	private val device: String,
	private val serverUrl: String = BuildConfig.ANALYTICS_URL,
	private val websiteId: String = BuildConfig.ANALYTICS_ID
) {

	val isAvailable = serverUrl.isNotEmpty() && websiteId.isNotEmpty()

	private val gson = Gson()
	private val waitingEvents = mutableListOf<Map<String, Any?>>()

	init {
		scope.launch {
			settings.sendsUsageNumbers.value.collect { isAllowed -> if (!isAllowed) forgetWaitingEvents() }
		}
	}

	/** At the first start, and once more if the question was closed without an answer. */
	fun shouldAsk(): Boolean = isAvailable && settings.usageQuestions.value.value < MAX_QUESTIONS

	fun answerQuestion(isAllowed: Boolean) {
		settings.usageQuestions.set(MAX_QUESTIONS)
		settings.sendsUsageNumbers.set(isAllowed)
	}

	fun closeQuestion() {
		settings.usageQuestions.set(settings.usageQuestions.value.value + 1)
	}

	fun count(event: UsageEvent) {
		val versions = mapOf("app_version" to BuildConfig.VERSION_NAME, "system_version" to Build.VERSION.RELEASE)
		add(path = "/", name = event.key, data = versions.takeIf { event == UsageEvent.AppStarted })
	}

	/** @param route of the navigation, only the part that names the kind of page is sent */
	fun countPage(route: String) {
		val page = route.substringBefore('/')
		if (page in COUNTED_PAGES) add(path = "/$page")
	}

	/** Call when the app is not visible any more. */
	@Synchronized
	fun sendWaitingEvents() {
		if (waitingEvents.isEmpty()) {
			return
		}

		val body = gson.toJson(waitingEvents).toRequestBody("application/json".toMediaType())
		waitingEvents.clear()

		scope.launch {
			try {
				httpClient.loadText(Request.Builder().url("$serverUrl/api/batch").post(body).build())
			} catch (e: IOException) {
				Timber.d("Usage numbers could not be sent.")
			}
		}
	}

	@Synchronized
	private fun add(path: String, name: String? = null, data: Map<String, String>? = null) {
		if (!isAvailable || !settings.sendsUsageNumbers.value.value) {
			return
		}

		val payload = mapOf(
			"website" to websiteId,
			"hostname" to "android.zapp",
			"language" to Locale.getDefault().language,
			"os" to "Android",
			"device" to device,
			// without it Umami derives the place of the user from the real address
			"ip" to "127.0.0.1",
			"url" to path,
			"name" to name,
			"data" to data
		)
		waitingEvents += mapOf("type" to "event", "payload" to payload)

		if (waitingEvents.size == MAX_EVENTS) {
			sendWaitingEvents()
		}
	}

	@Synchronized
	private fun forgetWaitingEvents() = waitingEvents.clear()
}

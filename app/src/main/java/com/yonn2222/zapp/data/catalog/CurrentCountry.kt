package com.yonn2222.zapp.data.catalog

import androidx.annotation.Keep
import com.google.gson.Gson
import com.yonn2222.zapp.data.catalog.arte.ArtePlayerConfig
import com.yonn2222.zapp.data.network.loadText
import com.yonn2222.zapp.data.settings.Setting
import java.io.IOException
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeoutOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import timber.log.Timber

private const val LIVE_STREAM = "https://api.arte.tv/api/player/v2/config/de/LIVE"

private val LIFETIME = 24.hours

/** After a failure or in another network. */
private val SHORTEST_PAUSE = 1.hours
private val TIMEOUT = 5.seconds

/** @param country null if nobody knew it, which is stored too so a failure is not repeated at once */
@Keep
data class KnownCountry(val country: String? = null, val askedAt: Long = 0, val network: String = "")

/**
 * Knows in which country the device is. ARTE names it in the answer for its live stream, so nobody else has to be asked.
 *
 * @param network a different text for every network, empty without one
 */
class CurrentCountry(
	private val httpClient: OkHttpClient,
	private val known: Setting<KnownCountry>,
	private val network: () -> String,
	private val currentMillis: () -> Long = System::currentTimeMillis
) {

	// whoever comes later gets the same answer
	private val mutex = Mutex()

	/** @return a code like "DE", null if nobody knows */
	suspend fun find(): String? = mutex.withLock {
		val last = known.value.value
		val network = network()
		val now = currentMillis()
		val isSameNetwork = network.isEmpty() || network == last.network
		val pause = if (last.country != null && isSameNetwork) LIFETIME else SHORTEST_PAUSE
		if (now - last.askedAt in 0 until pause.inWholeMilliseconds) return last.country

		val country = ask()
		// without a network nobody was asked
		if (country != null || network.isNotEmpty()) known.set(KnownCountry(country, now, network))
		country
	}

	private suspend fun ask(): String? {
		return try {
			val text = withTimeoutOrNull(TIMEOUT) {
				httpClient.loadText(Request.Builder().url(LIVE_STREAM).build())
			} ?: throw IOException("No answer in time.")
			val config = Gson().fromJson(text, ArtePlayerConfig::class.java)
			config?.data?.attributes?.restriction?.geoblocking?.userCountryCode?.uppercase()?.ifEmpty { null }
		} catch (e: Exception) {
			currentCoroutineContext().ensureActive()
			Timber.w(e, "could not find out the country")
			null
		}
	}
}

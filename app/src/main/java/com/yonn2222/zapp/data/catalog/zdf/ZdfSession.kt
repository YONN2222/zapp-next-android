package com.yonn2222.zapp.data.catalog.zdf

import com.yonn2222.zapp.data.network.HttpStatusException
import com.yonn2222.zapp.data.network.loadText
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import okhttp3.CacheControl
import okhttp3.OkHttpClient
import okhttp3.Request
import org.joda.time.DateTime
import java.io.IOException

private const val HOME_PAGE_URL = "https://www.zdf.de/"
private const val FALLBACK_HOME_CANONICAL = "mt2025-startseite-100"

// only characters that are allowed in a header, so a broken token never shows up in an error
private const val VALUE = "([A-Za-z0-9._~+/=-]+)"

/** What the public website hands to every anonymous visitor. Not a data class, so it cannot be printed. */
class ZdfSession(
	val apiToken: String,
	val videoToken: String,
	val expiresAt: DateTime,
	val appId: String,
	val webAppId: String,
	val playerId: String,
	val homeCanonical: String
)

fun parseZdfSession(html: String): ZdfSession {
	// the values are part of a script, where all quotes are escaped
	val text = html.replace("\\\"", "\"")

	fun find(name: String, pattern: String): MatchResult {
		return Regex(pattern).find(text) ?: throw IOException("ZDF home page has no $name.")
	}

	fun findToken(name: String) = find(name, """"$name":\{"apiToken":"$VALUE","expiresAt":"([^"]+)"""")

	val api = findToken("appToken")
	val video = findToken("videoToken")
	val expiryTimes = listOf(api, video).map { DateTime.parse(it.groupValues[2]) }

	return ZdfSession(
		apiToken = api.groupValues[1],
		videoToken = video.groupValues[1],
		expiresAt = expiryTimes.minBy { it.millis },
		appId = find("appId", """"contentAggregator":\{"appId":"$VALUE"""").groupValues[1],
		webAppId = find("web appId", """"appId":"(zdf-web-[A-Za-z0-9-]+)"""").groupValues[1],
		playerId = find("playerId", """"ptmdPlayerId":"$VALUE"""").groupValues[1],
		homeCanonical = Regex(""""collection":\{"canonical":"$VALUE"""").find(text)?.groupValues?.get(1)
			?: FALLBACK_HOME_CANONICAL
	)
}

/** Keeps the session in memory only and loads it once for all requests. */
class ZdfSessionProvider(private val httpClient: OkHttpClient) {

	private val mutex = Mutex()
	private var session: ZdfSession? = null

	/** Runs the request again with a new session if the server rejects the current one. */
	suspend fun <T> withSession(request: suspend (ZdfSession) -> T): T {
		val session = currentSession()

		return try {
			request(session)
		} catch (e: HttpStatusException) {
			if (e.code != 401 && e.code != 403) {
				throw e
			}

			forget(session)
			request(currentSession())
		}
	}

	private suspend fun currentSession(): ZdfSession = mutex.withLock {
		session?.takeIf { it.expiresAt.isAfterNow } ?: load().also { session = it }
	}

	private suspend fun forget(rejected: ZdfSession) = mutex.withLock {
		// another request may already have loaded a new one
		if (session === rejected) {
			session = null
		}
	}

	private suspend fun load(): ZdfSession {
		val request = Request.Builder()
			.url(HOME_PAGE_URL)
			.cacheControl(CacheControl.Builder().noStore().build())
			.build()

		return parseZdfSession(httpClient.loadText(request))
	}
}

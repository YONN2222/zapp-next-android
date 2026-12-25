package com.yonn2222.zapp.data.network

import android.os.SystemClock
import java.util.concurrent.ConcurrentHashMap
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds
import okhttp3.Headers.Companion.headersOf
import okhttp3.Interceptor
import okhttp3.Response

const val TOO_MANY_REQUESTS = 429
private const val RETRY_AFTER = "Retry-After"
private val FIRST_REST = 15.seconds
private val NEXT_REST = 180.seconds

/** The server has refused this request or an earlier one, because there were too many. */
class TooManyRequestsException : HttpStatusException(TOO_MANY_REQUESTS)

/**
 * Leaves a server alone for a while after it has refused a request, because every further one makes
 * the refusal last longer. Other servers are not affected.
 */
class ServerRests(val currentMillis: () -> Long = SystemClock::elapsedRealtime) : Interceptor {

	/** The end of the last rest of every server that has refused something. */
	private val ends = ConcurrentHashMap<String, Long>()

	fun hasRefused(host: String): Boolean = ends.containsKey(host)

	/** @return 0 if the server may be asked */
	fun millisLeft(host: String): Long = ends[host]?.let { (it - currentMillis()).coerceAtLeast(0) } ?: 0

	override fun intercept(chain: Interceptor.Chain): Response {
		val host = chain.request().url.host
		if (millisLeft(host) > 0) throw TooManyRequestsException()

		val startedAt = currentMillis()
		val response = chain.proceed(chain.request())
		if (response.code == TOO_MANY_REQUESTS) {
			onRefused(host, startedAt, retryAfter(response.header(RETRY_AFTER)))
		}
		return response
	}

	@Synchronized
	private fun onRefused(host: String, startedAt: Long, retryAfter: Duration?) {
		val lastEnd = ends[host]
		// it was sent together with the one that began the rest, so it says nothing new
		if (lastEnd != null && startedAt < lastEnd) return

		val rest = maxOf(retryAfter ?: Duration.ZERO, if (lastEnd == null) FIRST_REST else NEXT_REST)
		ends[host] = currentMillis() + rest.inWholeMilliseconds
	}
}

/** The pause the server asks for, in seconds or until a date. */
fun retryAfter(value: String?): Duration? {
	if (value == null) return null
	val seconds = value.toIntOrNull()?.seconds
	val untilDate = headersOf(RETRY_AFTER, value).getDate(RETRY_AFTER)
		?.let { (it.time - System.currentTimeMillis()).milliseconds }

	return (seconds ?: untilDate)?.coerceAtLeast(Duration.ZERO)
}

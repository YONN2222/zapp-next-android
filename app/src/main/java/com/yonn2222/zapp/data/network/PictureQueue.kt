package com.yonn2222.zapp.data.network

import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.withContext

private const val MAX_ATTEMPTS = 5
private const val MAX_REQUESTS_PER_SERVER = 4

/** Refuses an address that asks for more, so it gets some pictures at once and then this many millis for each. */
private const val STRICT_SERVER = "www.zdf.de"
private const val PICTURES_AT_ONCE = 12
private const val MILLIS_PER_PICTURE = 1000L / 3

/**
 * Asks every server for few pictures at the same time, because the one of ZDF refuses an address
 * that asks for too many. The pictures of a server that rests wait until it may be asked again.
 */
class PictureQueue(private val rests: ServerRests) {

	private val servers = ConcurrentHashMap<String, Server>()

	/**
	 * A picture that nobody wants any more is dropped while it waits, but a running request ends.
	 *
	 * @param isAhead true if the picture is not on the screen yet, all others go first
	 * @param request throws [TooManyRequestsException] if the server refuses it
	 */
	suspend fun <T> load(host: String, isAhead: Boolean, request: suspend () -> T): T {
		val server = servers.getOrPut(host) { Server(host, rests) }
		var attempt = 1

		while (true) {
			server.waitForTurn(isAhead)

			try {
				return withContext(NonCancellable) { request() }
			} catch (e: TooManyRequestsException) {
				if (attempt++ == MAX_ATTEMPTS) throw e
			} finally {
				server.onEnd()
			}
			currentCoroutineContext().ensureActive()
		}
	}
}

private class Server(private val host: String, private val rests: ServerRests) {

	private class Waiting(val isAhead: Boolean)

	/** Everyone who waits looks again when this changes. */
	private val changes = MutableStateFlow(0)

	// only used while holding the lock of this object
	private val waiting = mutableListOf<Waiting>()
	private var running = 0

	/** When the next picture would start if all of them had the pace of [STRICT_SERVER]. */
	private var plannedStart = 0L

	suspend fun waitForTurn(isAhead: Boolean) {
		val own = Waiting(isAhead)
		synchronized(this) { waiting.add(own) }

		try {
			while (true) {
				val change = changes.value
				val millisLeft = synchronized(this) {
					// the first one that is on the screen, or the first one if none is
					val next = waiting.find { !it.isAhead } ?: waiting.first()
					// after a refusal one request follows the other until the app ends
					val limit = if (rests.hasRefused(host)) 1 else MAX_REQUESTS_PER_SERVER
					val waitLeft = maxOf(rests.millisLeft(host), if (next === own) paceLeft() else 0)

					if (waitLeft == 0L && running < limit && next === own) {
						running++
						plannedStart = maxOf(plannedStart, rests.currentMillis()) + MILLIS_PER_PICTURE
						return
					}
					waitLeft
				}

				if (millisLeft > 0) delay(millisLeft) else changes.first { it != change }
			}
		} finally {
			synchronized(this) { waiting.remove(own) }
			changes.update { it + 1 }
		}
	}

	private fun paceLeft(): Long {
		if (host != STRICT_SERVER) return 0
		val earliestStart = plannedStart - (PICTURES_AT_ONCE - 1) * MILLIS_PER_PICTURE

		return (earliestStart - rests.currentMillis()).coerceAtLeast(0)
	}

	fun onEnd() {
		synchronized(this) { running-- }
		changes.update { it + 1 }
	}
}

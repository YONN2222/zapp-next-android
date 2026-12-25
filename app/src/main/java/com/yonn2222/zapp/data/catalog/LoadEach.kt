package com.yonn2222.zapp.data.catalog

import com.yonn2222.zapp.data.network.TooManyRequestsException
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import timber.log.Timber

private const val MAX_PARALLEL_REQUESTS = 4

/**
 * Loads the parts of a page a few at a time and leaves out those that fail.
 *
 * @param isOneServer if it refuses a part, the page would stay full of gaps, so then everything fails
 * @throws Exception the first error, if every part fails
 */
suspend fun <P, R> loadEach(parts: Iterable<P>, isOneServer: Boolean = true, load: suspend (P) -> R): List<R> {
	val semaphore = Semaphore(MAX_PARALLEL_REQUESTS)

	val results = coroutineScope {
		parts.map { part ->
			async { semaphore.withPermit { loadOrError(part, load) } }
		}.awaitAll()
	}

	if (results.isNotEmpty() && results.all { it.isFailure }) {
		results.first().getOrThrow()
	}

	results.find { isOneServer && it.exceptionOrNull() is TooManyRequestsException }?.getOrThrow()

	return results.filter { it.isSuccess }.map { it.getOrThrow() }
}

/** @return the error instead of throwing it, unless the loading was cancelled */
suspend fun <P, R> loadOrError(part: P, load: suspend (P) -> R): Result<R> {
	return try {
		Result.success(load(part))
	} catch (e: Exception) {
		// a cancelled page load must stop, other errors only cost this part
		currentCoroutineContext().ensureActive()
		Timber.w(e, "could not load a part of the page")
		Result.failure(e)
	}
}

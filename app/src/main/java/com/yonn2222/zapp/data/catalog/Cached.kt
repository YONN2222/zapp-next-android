package com.yonn2222.zapp.data.catalog

import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes

val CACHE_LIFETIME = 15.minutes

/** Something a broadcaster has answered. */
class Cached<T>(val value: T, private val loadedAt: Long) {

	/** A time in the future is not fresh, the clock was changed since. */
	fun isFresh(nowMillis: Long, lifetime: Duration = CACHE_LIFETIME): Boolean {
		return nowMillis - loadedAt in 0 until lifetime.inWholeMilliseconds
	}
}

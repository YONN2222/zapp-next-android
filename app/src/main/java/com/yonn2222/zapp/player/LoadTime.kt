package com.yonn2222.zapp.player

import android.os.SystemClock
import timber.log.Timber

/** Measures how long the first picture of a video takes. */
class LoadTime {

	/** Null once the picture is there. */
	private var startedAt: Long? = null
	private var preparedAt = 0L

	fun start() {
		startedAt = SystemClock.elapsedRealtime()
	}

	fun onPrepared() {
		preparedAt = SystemClock.elapsedRealtime()
	}

	fun onFirstPicture() {
		startedAt?.let {
			Timber.d("first picture after %d ms, prepared after %d ms", SystemClock.elapsedRealtime() - it, preparedAt - it)
		}
		startedAt = null
	}
}

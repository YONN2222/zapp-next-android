package com.yonn2222.zapp.data.network

import android.content.Context
import android.net.ConnectivityManager
import androidx.core.content.getSystemService

private const val VALID_MILLIS = 2_000L

/** Tells whether to save data. The system takes long to answer, so it is not asked for every picture of a page. */
class MeteredNetwork(
	private val currentMillis: () -> Long = System::currentTimeMillis,
	private val askSystem: () -> Boolean
) {

	private class Answer(val isMetered: Boolean, val time: Long)

	@Volatile
	private var last: Answer? = null

	/** Mobile data and data saver, but not if there is no network at all. */
	val isUsed: Boolean
		get() {
			val now = currentMillis()
			last?.let { if (now - it.time in 0 until VALID_MILLIS) return it.isMetered }

			return askSystem().also { last = Answer(it, now) }
		}
}

fun createMeteredNetwork(context: Context): MeteredNetwork {
	val connectivity = context.getSystemService<ConnectivityManager>()!!
	// no network counts as metered too, but then only stored pictures can be shown
	return MeteredNetwork { connectivity.activeNetwork != null && connectivity.isActiveNetworkMetered }
}

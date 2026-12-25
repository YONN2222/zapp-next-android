package com.yonn2222.zapp.player

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.os.Build
import android.os.Handler
import android.os.Looper
import androidx.core.content.getSystemService

/**
 * Knows whether loading costs data volume, in mobile networks and also in the hotspot of a phone.
 *
 * @param onChange called on the main thread
 */
class MobileDataWatcher(context: Context, private val onChange: () -> Unit) {

	private val connectivityManager = context.getSystemService<ConnectivityManager>()!!
	private val mainHandler = Handler(Looper.getMainLooper())

	/** False without any network. */
	@Volatile
	var isOnMobileData = readFromSystem()
		private set

	private val callback = object : ConnectivityManager.NetworkCallback() {

		override fun onCapabilitiesChanged(network: Network, capabilities: NetworkCapabilities) {
			if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
				update(!capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_METERED))
			} else {
				update(readFromSystem())
			}
		}

		override fun onLost(network: Network) = update(readFromSystem())
	}

	init {
		if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
			connectivityManager.registerDefaultNetworkCallback(callback)
		} else {
			connectivityManager.registerNetworkCallback(NetworkRequest.Builder().build(), callback)
		}
	}

	fun stop() = connectivityManager.unregisterNetworkCallback(callback)

	/** The system also calls a missing network metered. */
	private fun readFromSystem(): Boolean {
		return connectivityManager.activeNetwork != null && connectivityManager.isActiveNetworkMetered
	}

	private fun update(isOnMobileData: Boolean) {
		if (isOnMobileData != this.isOnMobileData) {
			this.isOnMobileData = isOnMobileData
			mainHandler.post(onChange)
		}
	}
}

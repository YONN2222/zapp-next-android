package com.yonn2222.zapp.data.network

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import androidx.core.content.getSystemService
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update

/** Counts how often there was a new connection, so what has failed without one can be loaded again. */
class NetworkReturns(context: Context) {

	private val _count = MutableStateFlow(0)
	val count: StateFlow<Int> = _count

	init {
		val withInternet = NetworkRequest.Builder().addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET).build()
		val callback = object : ConnectivityManager.NetworkCallback() {
			override fun onAvailable(network: Network) = _count.update { it + 1 }
		}

		context.getSystemService<ConnectivityManager>()!!.registerNetworkCallback(withInternet, callback)
	}
}

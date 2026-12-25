package com.yonn2222.zapp.data.catalog

import com.yonn2222.zapp.data.network.HttpStatusException
import com.yonn2222.zapp.data.network.loadText
import okhttp3.OkHttpClient
import okhttp3.Request

private val GEO_BLOCKED_STATUSES = setOf(403, 451)

/**
 * For answers that only name the allowed countries. The stream itself tells whether it can be played here.
 *
 * @throws GeoBlockedException
 */
suspend fun OkHttpClient.checkCountry(hlsUrl: String) {
	try {
		loadText(Request.Builder().url(hlsUrl).build())
	} catch (e: HttpStatusException) {
		throw if (e.code in GEO_BLOCKED_STATUSES) GeoBlockedException() else e
	}
}

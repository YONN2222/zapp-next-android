package com.yonn2222.zapp.player.versions.api

import okhttp3.OkHttpClient
import okhttp3.ResponseBody
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import retrofit2.http.GET
import retrofit2.http.Path
import retrofit2.http.Url

fun createBroadcasterApi(client: OkHttpClient): IBroadcasterApiService {
	return Retrofit.Builder()
		// required by retrofit, all endpoints define their own absolute url
		.baseUrl("https://api.ardmediathek.de/")
		.client(client)
		.addConverterFactory(GsonConverterFactory.create())
		.build()
		.create(IBroadcasterApiService::class.java)
}

/**
 * Public apis of the broadcasters own media libraries.
 * They know more languages of a show than the MediathekView api does.
 */
interface IBroadcasterApiService {

	@GET("https://api.ardmediathek.de/page-gateway/pages/ard/item/{id}?embedded=true&mcV6=true")
	suspend fun getArdShow(@Path("id") id: String): ArdShow

	@GET("https://api.arte.tv/api/player/v2/config/de/{id}")
	suspend fun getArteShow(@Path("id") id: String): ArteShow

	@GET
	suspend fun getHlsPlaylist(@Url url: String): ResponseBody

}

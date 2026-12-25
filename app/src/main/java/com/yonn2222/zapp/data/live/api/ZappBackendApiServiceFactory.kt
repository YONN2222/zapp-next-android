package com.yonn2222.zapp.data.live.api

import android.content.Context
import com.yonn2222.zapp.R
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory

class ZappBackendApiServiceFactory(
	private val context: Context,
	private val client: OkHttpClient
) {

	fun create(): IZappBackendApiService {
		return Retrofit.Builder()
			.baseUrl(context.getString(R.string.zapp_backend_url))
			.client(client)
			.addConverterFactory(GsonConverterFactory.create())
			.build()
			.create(IZappBackendApiService::class.java)
	}

}

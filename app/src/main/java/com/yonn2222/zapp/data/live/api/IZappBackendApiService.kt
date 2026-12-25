package com.yonn2222.zapp.data.live.api

import com.yonn2222.zapp.data.live.api.model.ChannelInfo
import com.yonn2222.zapp.data.live.api.model.ShowResponse
import retrofit2.http.GET
import retrofit2.http.Path

interface IZappBackendApiService {

	@GET("shows/{channelName}")
	suspend fun getShows(@Path("channelName") channelName: String): ShowResponse

	@GET("channelInfoList")
	suspend fun getChannelInfoList(): Map<String, ChannelInfo>
}

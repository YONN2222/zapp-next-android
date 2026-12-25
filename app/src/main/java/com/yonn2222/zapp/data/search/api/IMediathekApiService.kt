package com.yonn2222.zapp.data.search.api

import com.yonn2222.zapp.data.search.api.request.QueryRequest
import com.yonn2222.zapp.data.search.api.result.MediathekAnswer
import retrofit2.http.Body
import retrofit2.http.Headers
import retrofit2.http.POST

interface IMediathekApiService {

	@Headers("Content-Type: application/json")
	@POST("query")
	suspend fun listShows(@Body queryRequest: QueryRequest): MediathekAnswer

}

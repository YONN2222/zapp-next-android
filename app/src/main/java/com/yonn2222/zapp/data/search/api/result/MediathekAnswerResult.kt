package com.yonn2222.zapp.data.search.api.result

import androidx.annotation.Keep
import com.yonn2222.zapp.data.library.MediathekShow

@Keep
data class MediathekAnswerResult(

	var results: List<MediathekShow>,
	var queryInfo: QueryInfoResult

)

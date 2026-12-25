package com.yonn2222.zapp.data.live.api.model

import androidx.annotation.Keep

@Keep
class ShowResponse(
	private val shows: List<Show>? = null
) {

	val show: Show
		get() = shows!![0]

	val isSuccess: Boolean
		get() = !shows.isNullOrEmpty()
}

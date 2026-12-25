package com.yonn2222.zapp.data.live

import org.joda.time.DateTime

data class LiveShow(
	var title: String,
	var subtitle: String? = null,
	var description: String? = null,
	var startTime: DateTime? = null,
	var endTime: DateTime? = null
)

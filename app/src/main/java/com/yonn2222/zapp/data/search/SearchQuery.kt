package com.yonn2222.zapp.data.search

import androidx.room.Entity
import org.joda.time.DateTime

@Entity(primaryKeys = ["profileId", "query"])
data class SearchQuery(
	val profileId: String,
	val query: String,
	val date: DateTime
)

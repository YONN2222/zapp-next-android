package com.yonn2222.zapp.data.search

import androidx.annotation.Keep

@Keep
enum class SearchOrder {
	Relevance,
	Newest,
	Shortest,
	Longest
}

@Keep
data class SearchFilter(
	/**
	 * Empty means all. Keys of [com.yonn2222.zapp.data.catalog.Broadcaster] in the search,
	 * ids of [com.yonn2222.zapp.data.search.api.request.MediathekChannel] in the classic mode.
	 */
	val broadcasters: Set<String> = emptySet(),
	val minMinutes: Int? = null,
	val maxMinutes: Int? = null,
	val onlyWithSubtitles: Boolean = false
) {

	/** @param seconds series have no length and are always allowed */
	fun allowsLength(seconds: Int?): Boolean {
		return seconds == null ||
			(minMinutes == null || seconds >= minMinutes * 60) &&
			(maxMinutes == null || seconds <= maxMinutes * 60)
	}
}

/** Everything that decides about the results of a search. */
@Keep
data class SearchRequest(
	val query: String = "",
	val filter: SearchFilter = SearchFilter(),
	val order: SearchOrder = SearchOrder.Relevance
)

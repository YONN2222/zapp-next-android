package com.yonn2222.zapp.data.search

import androidx.annotation.Keep

/** In front of the id in [OwnRow.key]. */
const val OWN_ROW_PREFIX = "own:"

/**
 * A row of home the user has made: a saved search or a collection.
 *
 * @param key identifies the row in the order of home, see [com.yonn2222.zapp.data.settings.EntryOrder]
 * @param search null for the row of a collection
 */
@Keep
data class OwnRow(
	val key: String,
	val title: String,
	val search: SearchRequest?,
	val collectionId: String? = null,

	/** Only a backup of the iOS app has it: "series", "films" or "videos". Kept, so it gets back there. */
	val tab: String? = null
)

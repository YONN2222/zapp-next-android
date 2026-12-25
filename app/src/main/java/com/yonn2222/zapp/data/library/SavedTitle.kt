package com.yonn2222.zapp.data.library

import androidx.room.Entity
import com.yonn2222.zapp.data.catalog.CatalogItem
import com.yonn2222.zapp.data.search.itemOfBroadcaster
import org.joda.time.DateTime

/** Something a profile has put on its list. Has either an [item] or a [show]. */
@Entity(primaryKeys = ["profileId", "libraryId"])
data class SavedTitle(
	val profileId: String,
	val libraryId: String,
	val savedAt: DateTime,

	/** The highest one comes first. Not always in the order of [savedAt], imported titles go to the end. */
	val position: Int,

	/** From the catalog, can also be a whole series. */
	val item: CatalogItem?,

	/** Only known to the classic search. */
	val show: MediathekShow?
) {
	/** The same for a video from the catalog and from the classic search, if its broadcaster is known. */
	val videoId: String
		get() = item?.libraryId ?: show?.itemOfBroadcaster()?.libraryId ?: libraryId
}

/** A video can be saved in the catalog and in the classic search, but is listed only once. */
fun withoutCopies(titles: List<SavedTitle>): List<SavedTitle> {
	return titles.groupBy { it.videoId }.values.map { copies -> copies.find { it.item != null } ?: copies.first() }
}

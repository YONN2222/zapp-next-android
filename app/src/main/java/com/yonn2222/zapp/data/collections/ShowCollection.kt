package com.yonn2222.zapp.data.collections

import androidx.room.Entity
import com.yonn2222.zapp.data.catalog.CatalogItem
import com.yonn2222.zapp.data.library.MediathekShow
import org.joda.time.DateTime

/** The names are stored on the device, so they must never change. */
enum class CollectionOrder {
	Added,
	Title,
	Manual
}

/** Own list of a profile with a name. */
@Entity(primaryKeys = ["profileId", "id"])
data class ShowCollection(
	val profileId: String,
	val id: String,
	val name: String,
	val createdAt: DateTime,
	val sortOrder: CollectionOrder = CollectionOrder.Added
)

/** Something that is part of a [ShowCollection]. Has either an [item] or a [show]. */
@Entity(primaryKeys = ["profileId", "collectionId", "libraryId"])
data class CollectionShow(
	val profileId: String,
	val collectionId: String,
	val libraryId: String,
	val addedAt: DateTime,

	/** Only counts for [CollectionOrder.Manual]. */
	val position: Int,

	val item: CatalogItem?,

	/** Only known to the classic search. */
	val show: MediathekShow?
)

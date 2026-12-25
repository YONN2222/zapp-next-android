package com.yonn2222.zapp.data.collections

import com.yonn2222.zapp.data.library.KeptTitle
import java.text.Collator

/** A [ShowCollection] with its shows. */
data class OwnCollection(
	val id: String,
	val name: String,
	val sortOrder: CollectionOrder,

	/** In the order sorted by hand, new ones first. */
	val shows: List<CollectionShow>
) {
	val sortedShows: List<CollectionShow>
		get() = when (sortOrder) {
			CollectionOrder.Added -> shows.sortedByDescending { it.addedAt }
			CollectionOrder.Title -> Collator.getInstance().let { collator ->
				shows.sortedWith { first, second -> collator.compare(first.title.title, second.title.title) }
			}

			CollectionOrder.Manual -> shows
		}

	operator fun contains(libraryId: String) = shows.any { it.libraryId == libraryId }
}

val CollectionShow.title: KeptTitle
	get() = KeptTitle(libraryId, item, show)

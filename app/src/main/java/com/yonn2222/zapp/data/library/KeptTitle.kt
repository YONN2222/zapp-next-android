package com.yonn2222.zapp.data.library

import com.yonn2222.zapp.data.catalog.CatalogItem

/** What a profile can put on its list or into a collection. Has either an [item] or a [show]. */
data class KeptTitle(
	/** Also the id of the entry on the list and in a collection. */
	val libraryId: String,
	val item: CatalogItem?,

	/** Only known to the classic search. */
	val show: MediathekShow?
) {
	val title: String
		get() = item?.title ?: show?.title.orEmpty()

	companion object {

		fun of(item: CatalogItem) = KeptTitle(item.libraryId, item, show = null)

		/** A video of the classic search that has a page in the catalog is kept as that. */
		fun of(show: MediathekShow): KeptTitle {
			val item = show.toCatalogItem()
			return KeptTitle(show.apiId, item, show.takeIf { item == null })
		}
	}
}

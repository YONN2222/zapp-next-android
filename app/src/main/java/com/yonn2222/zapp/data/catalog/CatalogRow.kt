package com.yonn2222.zapp.data.catalog

import androidx.annotation.Keep

/** Titled row of items on a page like home, as one broadcaster delivers it. */
@Keep
data class CatalogRow(
	val id: String,
	val title: String,
	val items: List<CatalogItem>,

	/** Titles the broadcaster wants to show largest. */
	val isStage: Boolean = false,

	/** Key of the following items for [CatalogSource.loadRowPage], null if there are no more. */
	val nextPage: String? = null,

	/** Key of the group in [RowGroups], null for rows that are not in the table. */
	val group: String? = null
)

private const val MAX_ITEMS_WITHOUT_PAGES = 24

/** For broadcasters whose lists are not loaded in pages. */
fun shortRow(id: String, title: String, items: List<CatalogItem>): CatalogRow {
	return CatalogRow(id, title, items.take(MAX_ITEMS_WITHOUT_PAGES))
}

/** Following items of a row. */
data class RowPage(val items: List<CatalogItem>, val nextPage: String?)

package com.yonn2222.zapp.data.catalog

import com.yonn2222.zapp.data.settings.EXPIRING_SOON

private const val MIN_ITEMS = 3

/** Saved and started videos that are removed soon, the same key as on iOS. */
const val EXPIRING_ROW = "expiring"

/** Position of all rows without a group, their titles change every day. */
const val CURRENT_TOPICS = "current_topics"

/** The default place of [CURRENT_TOPICS] is behind this group. */
private const val GROUP_BEFORE_CURRENT_TOPICS = "top_docs"

/**
 * Row of a page with the items of all broadcasters.
 *
 * @param group key in [RowGroups], null if the row keeps the title of the broadcaster
 * @param parts rows of the broadcasters, for loading more items
 */
data class JoinedRow(
	val group: String?,
	val title: String,
	val items: List<CatalogItem>,
	val parts: List<CatalogRow>,
	/** Set on home if the name of the row promises more broadcasters than this one. */
	val onlyFrom: Broadcaster? = null
) {
	/** Unique on a page and the same after every loading. */
	val key: String
		get() = group ?: "$CURRENT_TOPICS:${comparableTitle(title)}"

	val hasMoreItems: Boolean
		get() = parts.any { it.nextPage != null }
}

/** @return the groups in their default order together with [CURRENT_TOPICS] */
fun defaultRowOrder(groups: RowGroups): List<String> {
	val position = groups.keys.indexOf(GROUP_BEFORE_CURRENT_TOPICS) + 1
	return groups.keys.take(position) + CURRENT_TOPICS + groups.keys.drop(position)
}

/**
 * Joins rows of the same group or with the same title. The broadcasters take turns within a row.
 *
 * @param order keys as in [defaultRowOrder], rows of other groups are left out
 */
fun joinRows(rows: List<CatalogRow>, order: List<String>): List<JoinedRow> {
	val positions = order.withIndex().associate { it.value to it.index }

	return rows
		.groupBy { it.group ?: comparableTitle(it.title) }
		.values
		.map { parts ->
			JoinedRow(
				group = parts.first().group,
				title = parts.first().title.substringBefore(" | ").trim(),
				items = withoutCopies(interleave(parts.map { it.items })),
				parts = parts
			)
		}
		.filter { it.items.size >= MIN_ITEMS && (it.group ?: CURRENT_TOPICS) in positions }
		.sortedBy { positions[it.group ?: CURRENT_TOPICS] }
}

/**
 * Every show only stays in the first of these rows. What the user saved or started and is about to
 * end may appear in other rows too, and one show is enough for that row.
 */
fun removeRepeatedShows(rows: List<JoinedRow>): List<JoinedRow> {
	val shownItems = ItemCollection()

	return rows.mapNotNull { row ->
		if (row.group == EXPIRING_SOON) {
			return@mapNotNull row
		}

		row.copy(items = row.items.filter { shownItems.add(it) }).takeIf { it.items.size >= MIN_ITEMS }
	}
}

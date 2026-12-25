package com.yonn2222.zapp.data.catalog

import androidx.annotation.Keep
import com.google.gson.Gson
import java.io.Reader

const val ROW_GROUPS_FILE = "row-groups.json"

/** Key of the group with shows for children. */
const val KIDS_GROUP = "kids"

private const val MAX_ROWS = 14
private const val MAX_UNKNOWN_ROWS = 4

/** Groups that say nothing about what a show is like. */
private val GROUPS_WITHOUT_GENRE = setOf(
	"top_series", "top_films", "top_docs", "christmas", "new", "popular", "classics", "awarded", "region", "last_chance"
)

/** The broadcasters use many titles for the same kind of row, this table says which belong together. */
class RowGroups(json: Reader) {

	@Keep
	private class Table(val groups: List<Group>, val skipped: List<String>)

	@Keep
	private class Group(val key: String, val titles: List<String>, val zdfTabs: List<String>)

	private val table = json.use { Gson().fromJson(it, Table::class.java) }
	private val skippedTitles = table.skipped.toSet()

	private val groupsByTitleOrTab = table.groups.flatMap { group ->
		(group.titles + group.zdfTabs).map { it to group.key }
	}.toMap()

	/** In the order in which the groups are shown. */
	val keys = table.groups.map { it.key }

	/** @param id of the row, only the tabs of ZDF have ids that never change */
	fun groupOf(title: String, id: String): String? {
		return groupsByTitleOrTab[comparableTitle(title)] ?: groupsByTitleOrTab[id]
	}

	fun isGenre(group: String): Boolean = group in keys && group !in GROUPS_WITHOUT_GENRE

	/**
	 * Leaves out rows without videos and limits the others, those with a group come first. Pages for
	 * children have names of their own for almost every row, so there all of them count.
	 */
	fun <T> select(rows: List<T>, title: (T) -> String, id: (T) -> String, isKidsPage: Boolean = false): List<T> {
		val usableRows = rows.filterNot { isSkipped(title(it)) }
		if (isKidsPage) {
			return usableRows.take(MAX_ROWS)
		}

		val (known, unknown) = usableRows.partition { groupOf(title(it), id(it)) != null }

		return (known + unknown.take(MAX_UNKNOWN_ROWS)).take(MAX_ROWS)
	}

	private fun isSkipped(title: String): Boolean {
		val name = comparableTitle(title)

		return name.isEmpty() ||
			name in skippedTitles ||
			"newsletter" in name ||
			title.substringAfter(" | ", "").trim().equals("Trailer", ignoreCase = true)
	}
}

/** Two titles with the same result mean the same. "(OV)" or what follows after " | " is only an addition. */
fun comparableTitle(title: String): String {
	return withoutVariant(title.substringBefore(" | ")).trim().lowercase()
}

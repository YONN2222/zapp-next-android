package com.yonn2222.zapp.data.settings

import com.yonn2222.zapp.data.catalog.CURRENT_TOPICS
import com.yonn2222.zapp.data.catalog.EXPIRING_ROW
import com.yonn2222.zapp.data.catalog.HomeRules
import com.yonn2222.zapp.data.catalog.JoinedRow
import com.yonn2222.zapp.data.catalog.RowGroups
import com.yonn2222.zapp.data.search.OwnRow
import org.joda.time.LocalDate

/** The card of "Dein Zapp-Jahr", only in December and January. */
const val YEAR_IN_REVIEW = "year_in_review"
const val CONTINUE_WATCHING = "continue_watching"
const val LIVE_NOW = "live_now"
const val MY_LIST = "my_list"

/** Keys of the personal rows, the same as on iOS. */
const val FOR_YOU = "for_you"
const val BECAUSE_WATCHED = "because_watched"
const val EXPIRING_SOON = EXPIRING_ROW

/** Keys of everything the user can arrange on home, in the default order. */
fun defaultHomeEntries(groups: RowGroups, rules: HomeRules, ownRows: List<OwnRow>): List<String> {
	return listOf(YEAR_IN_REVIEW, CONTINUE_WATCHING, LIVE_NOW, FOR_YOU, MY_LIST) + rules.rows +
		listOf(BECAUSE_WATCHED, EXPIRING_SOON) + ownRows.map { it.key } + moreHomeEntries(groups, rules)
}

private const val CHRISTMAS = "christmas"

/** The row for Christmas only stands on home from 24 November to 6 January. */
fun isInSeason(entry: String, today: LocalDate = LocalDate.now()): Boolean {
	if (entry != CHRISTMAS) return true

	return when (today.monthOfYear) {
		11 -> today.dayOfMonth >= 24
		12 -> true
		1 -> today.dayOfMonth <= 6
		else -> false
	}
}

/** Off until somebody wants them, so home stays short. */
fun moreHomeEntries(groups: RowGroups, rules: HomeRules): List<String> {
	return listOf(CURRENT_TOPICS) + (groups.keys - rules.rows.toSet())
}

/** Whoever has arranged home keeps it as it is. */
fun arrangedHome(stored: EntryOrder, groups: RowGroups, rules: HomeRules): EntryOrder {
	return if (stored == EntryOrder()) EntryOrder(hiddenKeys = moreHomeEntries(groups, rules).toSet()) else stored
}

/**
 * A home nobody has arranged has at most [maximum] rows. Only rows of the catalog give way.
 *
 * @param filled entries that show a row which is not from the catalog
 */
fun limitedRows(
	entries: List<String>,
	rowsByEntry: Map<String, List<JoinedRow>>,
	filled: Set<String>,
	maximum: Int
): Map<String, List<JoinedRow>> {
	var count = 0

	return entries.associateWith { entry ->
		val rows = rowsByEntry[entry].orEmpty().take(maxOf(0, maximum - count))
		count += rows.size + if (entry in filled) 1 else 0
		rows
	}
}

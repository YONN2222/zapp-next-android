package com.yonn2222.zapp.data.personal

import com.yonn2222.zapp.data.catalog.CatalogItem
import com.yonn2222.zapp.data.catalog.CatalogItemKind
import com.yonn2222.zapp.data.catalog.JoinedRow
import com.yonn2222.zapp.data.catalog.RowGroups
import com.yonn2222.zapp.data.catalog.comparableTitle
import com.yonn2222.zapp.data.catalog.isSameShow
import kotlin.math.pow
import org.joda.time.DateTime

private const val HALF_LIFE_DAYS = 30.0
private const val MILLIS_PER_DAY = 86_400_000.0
private const val STOPPED_EARLY_AFTER_MILLIS = 5 * 60_000L

/**
 * Something the user watched or saved, the only input for personal rows. Never leaves the device.
 *
 * @param showId library id of the series, or of the video if it belongs to none
 * @param group key of a genre group in [RowGroups]
 * @param watchedShare watched part from 0 to 1, null for a saved show
 */
data class UserShow(
	val showId: String,
	val title: String,
	val kind: CatalogItemKind,
	val group: String?,
	val date: DateTime,
	val watchedShare: Double?
) {
	/** What this says about the taste, halved every 30 days. */
	fun points(now: DateTime): Double {
		val age = (now.millis - date.millis).coerceAtLeast(0)
		val points = when {
			watchedShare == null -> 2.0
			watchedShare >= 0.95 -> 3.0
			watchedShare > 0.5 -> 1.0
			watchedShare < 0.1 && age >= STOPPED_EARLY_AFTER_MILLIS -> -1.0
			else -> 0.0
		}

		return points * 0.5.pow(age / MILLIS_PER_DAY / HALF_LIFE_DAYS)
	}
}

/** Finds a show again, also the same series at another broadcaster. */
class ShowKeys(shows: List<UserShow> = emptyList()) {

	private val ids = shows.map { it.showId }.toHashSet()
	private val series = shows.filter { it.kind == CatalogItemKind.Series }.map { comparableTitle(it.title) }.toHashSet()

	operator fun contains(item: CatalogItem): Boolean {
		return item.libraryId in ids || item.kind == CatalogItemKind.Series && comparableTitle(item.title) in series
	}

	/** @return false if the show is already known */
	fun add(item: CatalogItem): Boolean {
		if (item in this) {
			return false
		}

		ids.add(item.libraryId)
		if (item.kind == CatalogItemKind.Series) series.add(comparableTitle(item.title))
		return true
	}
}

/** Genre group of a show: the first genre row it is in. */
fun genreOf(item: CatalogItem, rows: List<JoinedRow>, rowGroups: RowGroups): String? {
	return rows.find { row ->
		row.group?.let(rowGroups::isGenre) == true && row.items.any { isSameShow(it, item) }
	}?.group
}

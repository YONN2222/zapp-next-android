package com.yonn2222.zapp.data.personal

import com.yonn2222.zapp.data.catalog.Broadcaster
import com.yonn2222.zapp.data.catalog.CatalogItem
import com.yonn2222.zapp.data.catalog.CatalogItemKind
import com.yonn2222.zapp.data.catalog.JoinedRow
import com.yonn2222.zapp.data.catalog.RowGroups
import kotlin.math.floor
import org.joda.time.DateTime

private const val MAX_ITEMS = 20
private const val MIN_SHOWS = 5
private const val MAX_SAME_GENRE_IN_A_ROW = 3
private const val MAX_PER_ROW = 4
private const val PLACES_PER_OTHER_GENRE = 5

/** @param score in thousandths, so that rounding errors never decide about the order */
private class Candidate(val item: CatalogItem, val rowKey: String, val genre: String?, val score: Int)

/**
 * The row "Für dich". Pure and without chance: the same data always gives the same order, on iOS too.
 *
 * @param rows the joined rows that are loaded anyway, in the order of the page
 */
fun chooseForYou(rows: List<JoinedRow>, shows: List<UserShow>, rowGroups: RowGroups, now: DateTime): List<CatalogItem> {
	val watched = shows.filter { it.kind != CatalogItemKind.Live }
	val interesting = watched.filter { (it.watchedShare ?: 1.0) >= 0.1 }

	if (interesting.map { it.showId }.distinct().size < MIN_SHOWS) {
		return emptyList()
	}

	val points = watched
		.filter { it.group != null }
		.groupBy { it.group!! }
		.mapValues { (_, shows) -> shows.sumOf { it.points(now) } }
	val remaining = findCandidates(rows, watched, points, rowGroups, now).toMutableList()
	val chosen = mutableListOf<Candidate>()

	while (chosen.size < MAX_ITEMS) {
		val allowed = remaining.filter { isAllowed(it, chosen) }
		val isPlaceForOthers = chosen.size % PLACES_PER_OTHER_GENRE == PLACES_PER_OTHER_GENRE - 1
		// every fifth place shows something new
		val other = allowed.find { isPlaceForOthers && it.genre != null && (points[it.genre] ?: 0.0).let { p -> p >= 0 && p < 1 } }
		// takes the first of equal scores, which follows the order of the rows
		val next = other ?: allowed.maxByOrNull { it.score } ?: break

		chosen.add(next)
		remaining.remove(next)
	}

	return chosen.map { it.item }
}

private fun findCandidates(
	rows: List<JoinedRow>,
	shows: List<UserShow>,
	points: Map<String, Double>,
	rowGroups: RowGroups,
	now: DateTime
): List<Candidate> {
	val likedSources = shows
		.filter { it.watchedShare != null && it.points(now) > 0 }
		.mapNotNull { show -> Broadcaster.entries.find { show.showId.startsWith("${it.key}:") } }
	val known = ShowKeys(shows)
	val candidates = mutableListOf<Candidate>()

	for (row in rows) {
		for (item in row.items) {
			if (item.kind == CatalogItemKind.Live || !known.add(item)) continue

			val genre = row.group?.takeIf(rowGroups::isGenre) ?: genreOf(item, rows, rowGroups)
			val genrePoints = points[genre] ?: 0.0
			if (genrePoints < 0) continue

			// a broadcaster the user often watches adds up to a quarter
			val share = likedSources.count { it == item.source }.toDouble() / likedSources.size.coerceAtLeast(1)
			val score = genrePoints * (1 + 0.25 * share)
			candidates.add(Candidate(item, row.key, genre, floor(score * 1000 + 0.5).toInt()))
		}
	}

	return candidates
}

private fun isAllowed(candidate: Candidate, chosen: List<Candidate>): Boolean {
	val last = chosen.takeLast(MAX_SAME_GENRE_IN_A_ROW)
	val isTooMuchOfOneGenre = last.size == MAX_SAME_GENRE_IN_A_ROW && last.all { it.genre == candidate.genre }

	// no other row may become empty because its shows are here
	return !isTooMuchOfOneGenre && chosen.count { it.rowKey == candidate.rowKey } < MAX_PER_ROW
}

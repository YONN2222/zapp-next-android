package com.yonn2222.zapp.data.history

/** How long something was watched: a series, a video, a broadcaster or a genre. */
data class WatchTotal(val title: String, val seconds: Int, val imageUrl: String? = null)

/** Whole seconds, so that rounding errors never decide about an order. */
val List<HistoryEntry>.playedSeconds: Int
	get() = sumOf { it.playedSeconds }.toInt()

/** Series of all broadcasters with the same title are the same. */
val HistoryEntry.seriesKey: String?
	get() = seriesTitle?.trim()?.lowercase() ?: seriesId

/** All episodes of a series are one show. */
fun showTotals(entries: List<HistoryEntry>): List<WatchTotal> =
	totals(entries, key = { it.seriesKey ?: it.showId }, title = { it.seriesTitle ?: it.title })

fun seriesTotals(entries: List<HistoryEntry>): List<WatchTotal> = showTotals(entries.filter { it.seriesKey != null })

fun channelTotals(entries: List<HistoryEntry>): List<WatchTotal> =
	totals(entries, key = { it.channel.lowercase() }, title = { it.channel })

/** The titles are keys of "row-groups.json". */
fun genreTotals(entries: List<HistoryEntry>): List<WatchTotal> =
	totals(entries, key = { it.genre }, title = { it.genre.orEmpty() })

/** Most watched first, equal ones by name. Entries without a key are left out. */
private fun totals(
	entries: List<HistoryEntry>,
	key: (HistoryEntry) -> String?,
	title: (HistoryEntry) -> String
): List<WatchTotal> {
	return entries
		.filterNot { key(it).isNullOrEmpty() }
		.groupBy(key)
		.values
		.map { group ->
			val newestFirst = group.sortedByDescending { it.start }
			WatchTotal(
				title = title(newestFirst.first()),
				seconds = group.playedSeconds,
				imageUrl = newestFirst.firstNotNullOfOrNull { it.imageUrl }
			)
		}
		.sortedWith(compareByDescending<WatchTotal> { it.seconds }.thenBy { it.title.lowercase() })
}

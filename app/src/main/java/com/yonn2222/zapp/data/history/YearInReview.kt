package com.yonn2222.zapp.data.history

import org.joda.time.DateTime
import org.joda.time.DateTimeZone
import org.joda.time.Duration

private const val MINIMUM_SECONDS = 3 * 3600
private const val MINIMUM_SECONDS_OF_ONE_PAGE = 3600
private const val MINIMUM_SHOWS = 3
private const val MAXIMUM_SHOWS = 5

/** A longer break ends the evening. */
private val LONGEST_BREAK = Duration.standardMinutes(30)

/** "Dein Zapp-Jahr". A value that is null or empty has too little data, its page is left out. */
data class YearInReview(
	val year: Int,
	val seconds: Int,
	val topSeries: WatchTotal?,
	val topShows: List<WatchTotal>,
	val topChannel: WatchTotal?,

	/** The title is a key of "row-groups.json". */
	val topGenre: WatchTotal?,
	val topMonth: Month?,
	val longestEvening: Evening?,
	val viewer: ViewerType
) {
	/** @param number 1 to 12 */
	data class Month(val number: Int, val seconds: Int)

	data class Evening(val start: DateTime, val seconds: Int)
}

/** The year of the card on home: the running one in December, the last one in January, else null. */
fun yearOfCard(now: DateTime = DateTime.now(), zone: DateTimeZone = DateTimeZone.getDefault()): Int? {
	val today = now.toDateTime(zone)

	return when (today.monthOfYear) {
		12 -> today.year
		1 -> today.year - 1
		else -> null
	}
}

/** The years that "Statistik" offers, newest first. The running one only from December on. */
fun offeredYears(
	entries: List<HistoryEntry>,
	now: DateTime = DateTime.now(),
	zone: DateTimeZone = DateTimeZone.getDefault()
): List<YearInReview> {
	val newest = yearOfCard(now, zone) ?: (now.toDateTime(zone).year - 1)

	return entries.map { it.start.toDateTime(zone).year }
		.distinct()
		.filter { it <= newest }
		.sortedDescending()
		.mapNotNull { yearInReview(it, entries, zone) }
}

/** @return null if less than three hours were watched. An entry belongs to the year in which it started. */
fun yearInReview(
	year: Int,
	allEntries: List<HistoryEntry>,
	zone: DateTimeZone = DateTimeZone.getDefault()
): YearInReview? {
	val entries = allEntries.filter { it.start.toDateTime(zone).year == year }

	if (entries.playedSeconds < MINIMUM_SECONDS) {
		return null
	}

	return YearInReview(
		year = year,
		seconds = entries.playedSeconds,
		topSeries = seriesTotals(entries).firstOrNull(),
		topShows = showTotals(entries).takeIf { it.size >= MINIMUM_SHOWS }.orEmpty().take(MAXIMUM_SHOWS),
		topChannel = channelTotals(entries).firstOrNull(),
		topGenre = genreTotals(entries).firstOrNull()?.takeIf { it.seconds >= MINIMUM_SECONDS_OF_ONE_PAGE },
		topMonth = topMonth(entries, zone),
		longestEvening = longestEvening(entries),
		viewer = viewerType(entries, zone)
	)
}

/** @return null if everything was watched in one month */
private fun topMonth(entries: List<HistoryEntry>, zone: DateTimeZone): YearInReview.Month? {
	val months = entries
		.groupBy { it.start.toDateTime(zone).monthOfYear }
		.map { (number, monthEntries) -> YearInReview.Month(number, monthEntries.playedSeconds) }
		.sortedBy { it.number }

	// of equal ones this takes the first
	return months.takeIf { it.size > 1 }?.maxBy { it.seconds }
}

private fun longestEvening(entries: List<HistoryEntry>): YearInReview.Evening? {
	val evenings = mutableListOf<YearInReview.Evening>()
	var end: DateTime? = null

	entries.sortedBy { it.start }.forEach { entry ->
		val isSameEvening = end?.let { !entry.start.isAfter(it.plus(LONGEST_BREAK)) } ?: false
		val evening = if (isSameEvening) evenings.removeAt(evenings.lastIndex) else YearInReview.Evening(entry.start, 0)

		evenings.add(evening.copy(seconds = evening.seconds + entry.playedSeconds.toInt()))
		end = if (end?.isAfter(entry.end) == true) end else entry.end
	}

	return evenings.maxByOrNull { it.seconds }?.takeIf { it.seconds >= MINIMUM_SECONDS_OF_ONE_PAGE }
}

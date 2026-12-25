package com.yonn2222.zapp.data.history

import org.joda.time.DateTime
import org.joda.time.DateTimeZone

private const val LIST_LENGTH = 5

/** The numbers of the page "Statistik". */
data class WatchStatistics(
	val secondsThisWeek: Int,
	val secondsThisMonth: Int,
	val secondsThisYear: Int,

	/** Every video only counts once. */
	val finishedCount: Int,
	val topSeries: List<WatchTotal>,
	val topChannels: List<WatchTotal>
)

/** An entry belongs to the day on which it started. Weeks start on Monday. */
fun watchStatistics(
	entries: List<HistoryEntry>,
	now: DateTime = DateTime.now(),
	zone: DateTimeZone = DateTimeZone.getDefault()
): WatchStatistics {
	val today = now.toDateTime(zone)
	val week = today.withDayOfWeek(1).toLocalDate()
	val thisYear = entries.filter { it.start.toDateTime(zone).year == today.year }

	return WatchStatistics(
		secondsThisWeek = entries.filter { it.start.toDateTime(zone).withDayOfWeek(1).toLocalDate() == week }.playedSeconds,
		secondsThisMonth = thisYear.filter { it.start.toDateTime(zone).monthOfYear == today.monthOfYear }.playedSeconds,
		secondsThisYear = thisYear.playedSeconds,
		finishedCount = entries.filter { it.isFinished }.distinctBy { it.showId }.size,
		topSeries = seriesTotals(entries).take(LIST_LENGTH),
		topChannels = channelTotals(entries).take(LIST_LENGTH)
	)
}

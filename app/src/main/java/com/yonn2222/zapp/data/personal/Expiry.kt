package com.yonn2222.zapp.data.personal

import com.yonn2222.zapp.data.catalog.CatalogItem
import com.yonn2222.zapp.data.library.PersistedMediathekShow
import com.yonn2222.zapp.data.library.toCatalogItem
import org.joda.time.DateTime
import org.joda.time.Days

private const val SHOWN_DAYS = 7
private const val EXPIRY_HOUR = 18
private const val NIGHT_HOUR = 22

/**
 * Days of the calendar on the device.
 *
 * @return 0 on the last day, null if there is more time, no known end or it is already over
 */
fun daysLeft(end: DateTime?, now: DateTime = DateTime.now()): Int? {
	if (end == null || !end.isAfter(now)) {
		return null
	}

	return Days.daysBetween(now.toLocalDate(), end.withZone(now.zone).toLocalDate()).days.takeIf { it <= SHOWN_DAYS }
}

/** Saved and started videos with a known end that is not over. Finished ones are not missed. */
fun videosWithEnd(saved: List<CatalogItem>, started: List<PersistedMediathekShow>, now: DateTime): List<CatalogItem> {
	val knownIds = started.filter { it.isFinished }.map { it.mediathekShow.apiId }.toHashSet()

	return (started.mapNotNull { it.mediathekShow.toCatalogItem() } + saved)
		.filter { it.availableUntil?.isAfter(now) == true && knownIds.add(it.libraryId) }
}

/** For the row on home, the most urgent first. */
fun expiringSoon(saved: List<CatalogItem>, started: List<PersistedMediathekShow>, now: DateTime): List<CatalogItem> {
	return videosWithEnd(saved, started, now)
		.filter { daysLeft(it.availableUntil, now) != null }
		.sortedBy { it.availableUntil!!.millis }
}

/** Videos to tell about now: those that end tomorrow, in the evening and never at night. */
fun videosToNotify(videos: List<CatalogItem>, now: DateTime): List<CatalogItem> {
	if (now.hourOfDay !in EXPIRY_HOUR until NIGHT_HOUR) {
		return emptyList()
	}

	val tomorrow = now.toLocalDate().plusDays(1)
	return videos.filter { it.availableUntil?.withZone(now.zone)?.toLocalDate() == tomorrow }
}

/** @return the next evening before one of the videos ends, null if there is none */
fun nextExpiryNotification(videos: List<CatalogItem>, now: DateTime): DateTime? {
	return videos
		.mapNotNull { it.availableUntil?.withZone(now.zone)?.minusDays(1)?.withTime(EXPIRY_HOUR, 0, 0, 0) }
		.filter { it.isAfter(now) }
		.minByOrNull { it.millis }
}

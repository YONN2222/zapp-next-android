package com.yonn2222.zapp.data.history

import org.joda.time.DateTimeZone

private val CRIME_GENRES = setOf("crime", "true_crime")
private val DOCUMENTARY_GENRES = setOf("history", "science", "nature", "travel", "society", "culture", "people")
private const val FILM_LENGTH_SECONDS = 60 * 60

/**
 * What kind of viewer somebody was in a year.
 *
 * @param key name in the test data of both apps
 */
enum class ViewerType(val key: String) {
	NightOwl("night_owl"),
	Crime("crime"),
	Documentaries("docs"),
	Comedy("comedy"),
	Films("films"),
	Marathon("marathon"),
	Explorer("explorer")
}

/** The first rule that fits decides. */
fun viewerType(entries: List<HistoryEntry>, zone: DateTimeZone): ViewerType {
	val totalSeconds = entries.playedSeconds.toLong()

	fun isPart(percent: Int, seconds: Int) = seconds * 100L >= totalSeconds * percent
	fun secondsOf(matches: (HistoryEntry) -> Boolean) = entries.filter(matches).playedSeconds

	return when {
		isPart(33, secondsOf { isNight(it, zone) }) -> ViewerType.NightOwl
		isPart(40, secondsOf { it.genre in CRIME_GENRES }) -> ViewerType.Crime
		isPart(40, secondsOf { it.genre in DOCUMENTARY_GENRES }) -> ViewerType.Documentaries
		isPart(40, secondsOf { it.genre == "comedy" }) -> ViewerType.Comedy
		isPart(50, secondsOf { it.seriesKey == null && it.length >= FILM_LENGTH_SECONDS }) -> ViewerType.Films
		isPart(40, seriesTotals(entries).firstOrNull()?.seconds ?: 0) -> ViewerType.Marathon
		else -> ViewerType.Explorer
	}
}

/** From 22 to 5 o'clock. */
private fun isNight(entry: HistoryEntry, zone: DateTimeZone): Boolean {
	val hour = entry.start.toDateTime(zone).hourOfDay
	return hour >= 22 || hour < 5
}

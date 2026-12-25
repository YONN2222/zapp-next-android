package com.yonn2222.zapp.data.catalog

private val SEASON_NUMBER = Regex("Staffel (\\d+)")
private val NUMBER = Regex("\\d+")
private val YEAR = Regex("(Staffel )?(19|20)\\d\\d")

/** Number in the title, for example 1 for "1922 - Staffel 1". */
val Season.number: Int?
	get() = (SEASON_NUMBER.find(title)?.groupValues?.get(1) ?: NUMBER.find(title)?.value)?.toIntOrNull()

/** False for the years of running shows and for lists that only have the title of the series. */
val Season.isNumbered: Boolean
	get() = SEASON_NUMBER.containsMatchIn(title) && !isYear(title)

/** Running shows like news have a year instead of a season. */
fun isYear(seasonTitle: String): Boolean = YEAR.matches(seasonTitle.trim())

/**
 * Tells whether a show has no end, like news or a daily soap. It starts with the newest episode.
 *
 * @param episodes one page of the season
 * @param isSourceOrder the broadcaster chose the order, so descending numbers mean something
 */
fun isRunningShow(seasonTitle: String, episodes: List<Episode>, isSourceOrder: Boolean): Boolean {
	val numbers = episodes.mapNotNull { it.number }

	return isYear(seasonTitle) || numbers.isEmpty() || (isSourceOrder && numbers.first() > numbers.last())
}

/** @param episodes all episodes of the season, newest first */
fun completeSeason(seasonTitle: String, episodes: List<Episode>): EpisodePage {
	val isRunningShow = isRunningShow(seasonTitle, episodes, isSourceOrder = false)

	return EpisodePage(
		episodes = if (isRunningShow) episodes else episodes.sortedBy { it.number ?: Int.MAX_VALUE },
		nextPage = null,
		isRunningShow = isRunningShow
	)
}

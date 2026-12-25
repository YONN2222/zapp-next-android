package com.yonn2222.zapp.data.history

/** The pages of "Dein Zapp-Jahr" in their order. */
enum class YearPage {
	Hours,
	Series,
	Shows,
	Channel,
	Genre,
	Month,
	Evening,
	Viewer,
	Summary
}

/** A page without enough data is left out. */
val YearInReview.pages: List<YearPage>
	get() = YearPage.entries.filter { page ->
		when (page) {
			YearPage.Series -> topSeries != null
			YearPage.Shows -> topShows.isNotEmpty()
			YearPage.Channel -> topChannel != null
			YearPage.Genre -> topGenre != null
			YearPage.Month -> topMonth != null
			YearPage.Evening -> longestEvening != null
			YearPage.Hours, YearPage.Viewer, YearPage.Summary -> true
		}
	}

/** What the last page and the shared picture list. Without titles no series and no shows are named. */
fun YearInReview.summaryPages(showsTitles: Boolean): List<YearPage> {
	val listed = pages - YearPage.Summary - YearPage.Shows

	return when {
		!showsTitles -> listed - YearPage.Series
		topShows.isEmpty() -> listed
		else -> listed + YearPage.Shows
	}
}

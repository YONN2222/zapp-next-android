package com.yonn2222.zapp.data.history

import org.joda.time.DateTime
import org.joda.time.DateTimeZone
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** The numbers themselves are checked in [HistoryNumbersTest]. */
class YearPageTest {

	private val zone = DateTimeZone.forID("Europe/Berlin")

	@Test
	fun cardIsThereInDecemberAndJanuaryOfTheDevice() {
		fun year(now: String) = yearOfCard(DateTime.parse(now), zone)

		assertNull(year("2026-11-30T22:59:00Z"))
		assertEquals(2026, year("2026-11-30T23:00:00Z"))
		assertEquals(2026, year("2027-01-31T12:00:00Z"))
		assertNull(year("2027-02-01T12:00:00Z"))
	}

	@Test
	fun statisticsOfferTheRunningYearOnlyFromDecember() {
		val entries = listOf(
			entry("2025-05-01T12:00:00Z", hours = 4),
			entry("2026-05-01T12:00:00Z", hours = 4),
			entry("2024-05-01T12:00:00Z", hours = 1)
		)
		fun years(now: String) = offeredYears(entries, DateTime.parse(now), zone).map { it.year }

		assertEquals(listOf(2025), years("2026-11-01T12:00:00Z"))
		assertEquals(listOf(2026, 2025), years("2026-12-01T12:00:00Z"))
	}

	@Test
	fun pagesWithoutDataAreLeftOut() {
		// one video without a series or genre, in one month
		val review = yearInReview(2026, listOf(entry("2026-05-01T12:00:00Z", hours = 4)), zone)!!

		assertEquals(
			listOf(YearPage.Hours, YearPage.Channel, YearPage.Evening, YearPage.Viewer, YearPage.Summary),
			review.pages
		)
	}

	@Test
	fun pictureWithoutTitlesNamesNoSeriesAndNoShows() {
		val entries = listOf("a", "b", "c").map { entry("2026-05-01T12:00:00Z", hours = 2, series = it) }
		val review = yearInReview(2026, entries, zone)!!
		val titlePages = listOf(YearPage.Series, YearPage.Shows)

		assertEquals(titlePages, review.summaryPages(showsTitles = true).filter { it in titlePages })
		assertEquals(emptyList<YearPage>(), review.summaryPages(showsTitles = false).filter { it in titlePages })
	}

	private fun entry(start: String, hours: Int, series: String? = null) = HistoryEntry(
		id = "$start $series",
		showId = "show $series",
		title = "Title",
		channel = "ARD",
		seriesTitle = series,
		start = DateTime.parse(start),
		end = DateTime.parse(start).plusHours(hours),
		playedSeconds = hours * 3600.0
	)
}

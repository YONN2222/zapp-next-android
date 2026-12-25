package com.yonn2222.zapp.data.history

import com.yonn2222.zapp.data.catalog.testChannelTable
import com.yonn2222.zapp.data.sharedGson
import org.joda.time.DateTime
import org.joda.time.DateTimeZone
import org.junit.Assert.assertEquals
import org.junit.Test

/** The examples are the same as in the iOS app. */
class HistoryNumbersTest {

	private class Examples(val cases: List<Case>, val viewers: List<Viewer>)

	private class Case(
		val name: String,
		val timeZone: String,
		val now: DateTime,
		val year: Int,
		val entries: List<HistoryEntry>,
		val statistics: WatchStatistics,
		val review: Review?
	)

	private class Viewer(val viewer: String, val timeZone: String, val entries: List<HistoryEntry>)

	private class Review(
		val seconds: Int,
		val topSeries: WatchTotal?,
		val topShows: List<WatchTotal>?,
		val topChannel: WatchTotal?,
		val topGenre: WatchTotal?,
		val topMonth: YearInReview.Month?,
		val longestEvening: YearInReview.Evening?,
		val viewer: String
	)

	private val examples = sharedGson.fromJson(
		javaClass.getResource("/history/history.json")!!.readText(),
		Examples::class.java
	)

	@Test
	fun statisticsAreTheSameAsOnIos() {
		examples.cases.forEach { case ->
			val result = watchStatistics(case.entries.map { it.withChannelName(testChannelTable) }, case.now, DateTimeZone.forID(case.timeZone))

			assertEquals(
				case.name,
				case.statistics,
				result.copy(
					topSeries = result.topSeries.map { it.withoutImage() },
					topChannels = result.topChannels.map { it.withoutImage() }
				)
			)
		}
	}

	@Test
	fun reviewsAreTheSameAsOnIos() {
		examples.cases.forEach { case ->
			// the order of the entries must not matter
			val entries = case.entries.reversed().map { it.withChannelName(testChannelTable) }
			val result = yearInReview(case.year, entries, DateTimeZone.forID(case.timeZone))
			val expected = case.review

			assertEquals(case.name, expected == null, result == null)
			if (expected != null && result != null) {
				assertEquals(case.name, expected.seconds, result.seconds)
				assertEquals(case.name, expected.topSeries, result.topSeries?.withoutImage())
				assertEquals(case.name, expected.topShows.orEmpty(), result.topShows.map { it.withoutImage() })
				assertEquals(case.name, expected.topChannel, result.topChannel?.withoutImage())
				assertEquals(case.name, expected.topGenre, result.topGenre?.withoutImage())
				assertEquals(case.name, expected.topMonth, result.topMonth)
				assertEquals(case.name, expected.longestEvening?.start?.millis, result.longestEvening?.start?.millis)
				assertEquals(case.name, expected.longestEvening?.seconds, result.longestEvening?.seconds)
				assertEquals(case.name, expected.viewer, result.viewer.key)
			}
		}
	}

	@Test
	fun viewersAreTheSameAsOnIos() {
		assertEquals(examples.viewers.map { it.viewer }, ViewerType.entries.map { it.key })

		examples.viewers.forEach { example ->
			val review = yearInReview(2026, example.entries, DateTimeZone.forID(example.timeZone))
			assertEquals(example.viewer, review?.viewer?.key)
		}
	}

	@Test
	fun coverComesFromAnyEpisodeThatHasOne() {
		assertEquals("https://example.org/tatort.jpg", seriesTotals(examples.cases.first().entries).first().imageUrl)
	}

	private fun WatchTotal.withoutImage() = copy(imageUrl = null)
}

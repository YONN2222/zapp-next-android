package com.yonn2222.zapp.data.history

import android.app.Application
import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.yonn2222.zapp.data.catalog.testChannelTable
import com.yonn2222.zapp.data.library.MediathekShow
import com.yonn2222.zapp.data.library.ZappDatabase
import com.yonn2222.zapp.data.profiles.ActiveProfile
import com.yonn2222.zapp.data.profiles.FIRST_PROFILE
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.joda.time.DateTime
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class)
class HistoryRecorderTest {

	private val context = ApplicationProvider.getApplicationContext<Context>()
	private val database = Room.inMemoryDatabaseBuilder(context, ZappDatabase::class.java).build()
	private val history = HistoryRepository(database, ActiveProfile(context), testChannelTable)
	private var recorder = HistoryRecorder(database.historyDao())
	private val begin = DateTime.parse("2027-01-15T08:00:00Z")

	@After
	fun tearDown() = database.close()

	@Test
	fun pausesAndJumpsDoNotCount() = runBlocking {
		play("a", from = 0, seconds = 60)
		// ten minutes of pause, then on with the last minute
		play("a", from = 660, seconds = 60, position = 940)
		recorder.save()

		val entry = entries().single()
		assertEquals(120.0, entry.playedSeconds, 0.0)
		assertEquals(begin.millis, entry.start.millis)
		assertEquals(begin.plusSeconds(720).millis, entry.end.millis)
		assertEquals(true, entry.isFinished)
	}

	@Test
	fun anotherShowOrALongBreakIsANewEntryAndAGlimpseIsNone() = runBlocking {
		play("a", from = 0, seconds = 40)
		play("glimpse", from = 50, seconds = 10)
		play("b", from = 70, seconds = 40)
		play("b", from = 110 + 31 * 60, seconds = 40)
		recorder.save()

		assertEquals(listOf("b", "b", "a"), entries().map { it.showId })
		assertEquals(listOf(40.0, 40.0, 40.0), entries().map { it.playedSeconds })
	}

	@Test
	fun entryGoesOnAfterTheAppWasClosed() = runBlocking {
		play("a", from = 0, seconds = 40)
		recorder.save()

		recorder = HistoryRecorder(database.historyDao())
		play("a", from = 100, seconds = 40)
		recorder.save()

		assertEquals(listOf(80.0), entries().map { it.playedSeconds })
	}

	/** The app can be killed at any time. */
	@Test
	fun entryIsSavedWhileTheVideoIsPlaying() = runBlocking {
		play("a", from = 0, seconds = 65)

		assertEquals(60.0, entries().single().playedSeconds, 0.0)
	}

	@Test
	fun removedEntryDoesNotComeBackWhileItPlays() = runBlocking {
		play("a", from = 0, seconds = 40)
		play("b", from = 60, seconds = 40)
		recorder.save()

		history.remove(entries().first())
		recorder.save()
		assertEquals(listOf("a"), entries().map { it.showId })

		play("b", from = 101, seconds = 35)
		recorder.save()
		assertEquals(listOf(35.0, 40.0), entries().map { it.playedSeconds })

		history.removeAll()
		recorder.save()
		assertEquals(0, entries().size)
	}

	@Test
	fun entryBelongsToTheProfileThatWatches() = runBlocking {
		play("a", from = 0, seconds = 40)
		play("a", from = 41, seconds = 40, profileId = "other")
		recorder.save()

		assertEquals(listOf(40.0), entries().map { it.playedSeconds })
		assertEquals(listOf(40.0), database.historyDao().getAll("other").first().map { it.entry.playedSeconds })
	}

	@Test
	fun seriesOfAnEpisodeIsKnown() {
		val classicEpisode = show("x").copy(topic = "Tatort")

		assertEquals("Tatort", seriesTitle(show("ard:1").copy(topic = "Tatort", seriesId = "ard:tatort")))
		assertEquals(null, seriesTitle(show("ard:2").copy(topic = "Drama")))
		assertEquals("Tatort", seriesTitle(classicEpisode))
		assertEquals(classicEpisode.videoUrl, HistoryEntry.create(classicEpisode, begin).show.videoUrl)
	}

	@Test
	fun videoIsThereOnceADayAndLeavesWithAllItsTimes() = runBlocking {
		val nextDay = 24 * 60 * 60
		play("a", from = 0, seconds = 40)
		play("b", from = 60, seconds = 40)
		play("a", from = 120, seconds = 40, position = 500)
		play("a", from = nextDay, seconds = 40)
		recorder.save()

		val (second, first) = historyDays(entries()).values.toList()
		assertEquals(listOf("a"), second.map { it.showId })
		assertEquals(listOf("a", "b"), first.map { it.showId })
		assertEquals(0.54, first.first().share, 0.001)
		assertEquals(4, entries().size)

		history.remove(first.first())
		assertEquals(listOf("a", "b"), entries().map { it.showId })
		assertEquals(second, historyDays(entries()).values.first())
	}

	/** Reports like the player. */
	private suspend fun play(
		id: String,
		from: Int,
		seconds: Int,
		position: Int = 0,
		profileId: String = FIRST_PROFILE
	) {
		for (second in 0..seconds) {
			recorder.playing(
				show(id), profileId, (position + second) * 1000L, durationMillis = 1_000_000, now = begin.plusSeconds(from + second)
			)
		}
	}

	private suspend fun entries() = history.getEntries().first()

	private fun show(id: String) = MediathekShow(apiId = id, title = "Title", channel = "ARD", videoUrl = "https://a.de/$id.mp4")

	private fun seriesTitle(show: MediathekShow) = HistoryEntry.create(show, begin).seriesTitle
}

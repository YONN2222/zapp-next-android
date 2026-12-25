package com.yonn2222.zapp.data.personal

import android.app.Application
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.yonn2222.zapp.data.catalog.Broadcaster
import com.yonn2222.zapp.data.catalog.CatalogItem
import com.yonn2222.zapp.data.catalog.CatalogItemKind
import com.yonn2222.zapp.data.library.MediathekShow
import com.yonn2222.zapp.data.library.PersistedMediathekShow
import com.yonn2222.zapp.data.library.SavedTitle
import com.yonn2222.zapp.data.library.ZappDatabase
import kotlinx.coroutines.runBlocking
import org.joda.time.DateTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class)
class ExpiryTest {

	@Test
	fun everyProfileIsToldAboutItsOwnVideos() = runBlocking {
		val database = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext(), ZappDatabase::class.java).build()
		fun saved(profileId: String, id: String): SavedTitle {
			val item = video(id, now.plusDays(1))
			return SavedTitle(profileId, item.libraryId, now, position = 1, item, show = null)
		}
		database.savedTitleDao().add(listOf(saved("first", "a"), saved("second", "b")))

		val videos = videosWithEndByProfile(database, now)

		assertEquals(mapOf("first" to listOf("a"), "second" to listOf("b")), videos.mapValues { (_, items) -> items.map { it.id } })
		database.close()
	}

	private val now = DateTime(2026, 12, 24, 19, 0)

	private fun video(id: String, end: DateTime?) =
		CatalogItem(id, Broadcaster.Ard, CatalogItemKind.Video, id, availableUntil = end)

	@Test
	fun daysAreThoseOfTheCalendar() {
		assertEquals(0, daysLeft(now.plusHours(1), now))
		// only five hours later, but the next day
		assertEquals(1, daysLeft(DateTime(2026, 12, 25, 0, 0), now))
		assertEquals(7, daysLeft(DateTime(2026, 12, 31, 23, 0), now))
		assertNull(daysLeft(DateTime(2027, 1, 1, 0, 0), now))
		assertNull(daysLeft(now.minusMinutes(1), now))
		assertNull(daysLeft(null, now))
	}

	@Test
	fun mostUrgentFirstWithoutFinishedOnesAndCopies() {
		fun started(id: String, position: Long) = PersistedMediathekShow(
			playbackPosition = position,
			videoDuration = 1000,
			mediathekShow = MediathekShow("ard:$id", title = id, channel = "", videoUrl = "", availableUntil = now.plusDays(3))
		)
		val saved = listOf(video("later", now.plusDays(5)), video("seen", now.plusDays(1)), video("started", now.plusDays(3)))

		val videos = expiringSoon(saved, listOf(started("started", 500), started("seen", 1000)), now)

		assertEquals(listOf("ard:started", "ard:later"), videos.map { it.libraryId })
	}

	@Test
	fun notifiesOnlyInTheEveningBefore() {
		val videos = listOf(video("tomorrow", DateTime(2026, 12, 25, 12, 0)), video("later", DateTime(2026, 12, 30, 12, 0)))

		assertEquals(listOf("tomorrow"), videosToNotify(videos, now).map { it.title })
		assertEquals(emptyList<CatalogItem>(), videosToNotify(videos, now.withHourOfDay(17)))
		assertEquals(emptyList<CatalogItem>(), videosToNotify(videos, now.withHourOfDay(22)))
		assertEquals(DateTime(2026, 12, 29, 18, 0), nextExpiryNotification(videos, now))
		assertEquals(DateTime(2026, 12, 24, 18, 0), nextExpiryNotification(videos, now.withHourOfDay(9)))
	}
}

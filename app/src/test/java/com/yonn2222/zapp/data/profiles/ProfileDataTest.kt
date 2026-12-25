package com.yonn2222.zapp.data.profiles

import android.app.Application
import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.yonn2222.zapp.data.library.MediathekRepository
import com.yonn2222.zapp.data.library.MediathekShow
import com.yonn2222.zapp.data.library.SavedItemRepository
import com.yonn2222.zapp.data.library.ZappDatabase
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Two people on one device never see anything of each other. */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class)
class ProfileDataTest {

	private val context = ApplicationProvider.getApplicationContext<Context>()
	private val database = Room.inMemoryDatabaseBuilder(context, ZappDatabase::class.java).build()
	private val activeProfile = ActiveProfile(context)
	private val library = MediathekRepository(database, activeProfile)
	private val savedItems = SavedItemRepository(database, activeProfile)
	private val show = MediathekShow(apiId = "a", title = "Title", channel = "ARD", videoUrl = "https://a.de/a.mp4")

	@After
	fun tearDown() = database.close()

	@Test
	fun progressAndListBelongToOneProfile() = runBlocking {
		val id = library.persistOrUpdateShow(show).first().id
		library.setPlaybackPosition(id, positionMillis = 500, durationMillis = 1000)
		savedItems.toggle(show)

		activeProfile.change("other")

		assertEquals(0, library.getStartedShows().first().size)
		assertEquals(0, savedItems.getSavedTitles().first().size)
		assertEquals(0, library.persistOrUpdateShow(show).first().playbackPosition)
		library.resetAllPlaybackPositions()
		savedItems.remove("a")
		savedItems.removeAll()

		activeProfile.change(FIRST_PROFILE)

		assertEquals(500, library.getPersistedShow(id).first().playbackPosition)
		assertEquals(listOf("a"), savedItems.getSavedTitles().first().map { it.libraryId })
		savedItems.removeAll()
		assertEquals(0, savedItems.getSavedTitles().first().size)
	}

	@Test
	fun lastPositionOfThePlayerGoesToTheProfileThatWatched() = runBlocking {
		val id = library.persistOrUpdateShow(show).first().id
		activeProfile.change("other")
		library.persistOrUpdateShow(show).first()

		library.setPlaybackPosition(id, positionMillis = 500, durationMillis = 1000, profileId = FIRST_PROFILE)

		assertEquals(0, library.getPersistedShow(id).first().playbackPosition)
		activeProfile.change(FIRST_PROFILE)
		assertEquals(500, library.getPersistedShow(id).first().playbackPosition)
	}

	/** A new table without the column would mix the data of all people. */
	@Test
	fun everyTableHasAProfile() {
		val tables = buildList {
			database.openHelper.readableDatabase.query("SELECT name FROM sqlite_master WHERE type = 'table'").use {
				while (it.moveToNext()) add(it.getString(0))
			}
		}
		val sharedTables = listOf("PersistedMediathekShow", "room_master_table", "android_metadata", "sqlite_sequence")

		assertTrue("SavedTitle" in tables)
		(tables - sharedTables.toSet()).forEach { table ->
			database.openHelper.readableDatabase.query("SELECT * FROM $table").use {
				assertTrue(table, "profileId" in it.columnNames)
			}
		}
	}
}

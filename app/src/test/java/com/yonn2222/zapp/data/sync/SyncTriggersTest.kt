package com.yonn2222.zapp.data.sync

import android.app.Application
import com.yonn2222.zapp.data.library.KeptTitle
import com.yonn2222.zapp.data.library.SavedTitle
import com.yonn2222.zapp.data.profiles.FIRST_PROFILE
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.joda.time.DateTime
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class)
class SyncTriggersTest {

	private val device = TestDevice("phone", FakeCloud())
	private val dao = device.database.syncDao()

	@After
	fun tearDown() = device.database.close()

	@Test
	fun everyChangeHasATimeOfItsOwnAlsoInTheSameMillisecond() = runBlocking {
		val titles = device.database.savedTitleDao()
		val title = SavedTitle(FIRST_PROFILE, "ard:a", DateTime.now(), 1, series("a"), show = null)

		titles.add(listOf(title))
		val added = change(SAVED, "ard:a")
		// is already there
		titles.add(listOf(title))
		assertEquals(added, change(SAVED, "ard:a"))
		titles.delete("ard:a", FIRST_PROFILE)
		val deleted = change(SAVED, "ard:a")
		titles.add(listOf(title))
		val addedAgain = change(SAVED, "ard:a")

		assertTrue(added.changedAt in System.currentTimeMillis() - 60_000..System.currentTimeMillis())
		assertEquals(listOf(false, true, false), listOf(added, deleted, addedAgain).map { it.isDeleted })
		assertTrue(added.changedAt < deleted.changedAt && deleted.changedAt < addedAgain.changedAt)
	}

	@Test
	fun progressOnlyChangesWithThePosition() = runBlocking {
		device.watch("ard:a", 100)
		dao.save(listOf(SyncChange(FIRST_PROFILE, PROGRESS, "ard:a", EntryChange(5, "tv"))))

		val id = device.library.getPersistedShowByApiId("ard:a").first()!!.id
		device.library.addDownload(id)
		assertEquals(EntryChange(5, "tv"), change(PROGRESS, "ard:a"))

		device.library.resetPlaybackPosition("ard:a")
		assertTrue(change(PROGRESS, "ard:a").isDeleted)
		assertEquals(null, change(PROGRESS, "ard:a").changedBy)
	}

	@Test
	fun movingInACollectionOnlyChangesWhatHasMoved() = runBlocking {
		val id = device.collections.create("Urlaub")!!
		listOf("a", "b", "c").forEach { device.collections.toggle(KeptTitle.of(series(it)), id) }
		dao.save(dao.getChanges(FIRST_PROFILE).map { it.copy(change = EntryChange(5, "tv")) })
		// the first time gives every show the position it has in the list
		device.collections.move("ard:a", id, -1)
		dao.save(dao.getChanges(FIRST_PROFILE).map { it.copy(change = EntryChange(5, "tv")) })

		device.collections.move("ard:a", id, -1)

		val moved = dao.getChanges(FIRST_PROFILE).filter { it.change.changedBy == null }.map { it.entryId }
		assertEquals(setOf("$id/ard:a", "$id/ard:c"), moved.toSet())
		device.collections.toggle(KeptTitle.of(series("b")), id)
		assertTrue(change(COLLECTION_SHOWS, "$id/ard:b").isDeleted)

		// the shows are not deleted, they only have no collection any more
		device.collections.delete(id)
		assertEquals(
			setOf(id, "$id/ard:b"),
			dao.getChanges(FIRST_PROFILE).onEach { assertTrue(it.change.isDeleted) }.map { it.entryId }.toSet()
		)
	}

	@Test
	fun ownRowsAndFollowedSeriesKnowWhenTheyWereChanged() {
		device.ownRows.toggleCollection("c", "Urlaub")
		val key = device.ownRows.rows.value.single().key
		val added = device.settings.ownRowsChanges.value.value.getValue(key)
		device.ownRows.rename(key, "Ferien")
		val renamed = device.settings.ownRowsChanges.value.value.getValue(key)
		device.ownRows.delete(key)

		assertTrue(added.changedAt < renamed.changedAt)
		assertTrue(device.settings.ownRowsChanges.value.value.getValue(key).isDeleted)
	}

	private suspend fun change(list: String, id: String): EntryChange =
		dao.getChanges(FIRST_PROFILE).single { it.list == list && it.entryId == id }.change
}

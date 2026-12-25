package com.yonn2222.zapp.data.collections

import android.app.Application
import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.yonn2222.zapp.data.catalog.Broadcaster
import com.yonn2222.zapp.data.catalog.CatalogItem
import com.yonn2222.zapp.data.catalog.CatalogItemKind
import com.yonn2222.zapp.data.catalog.FakeCatalogSource
import com.yonn2222.zapp.data.catalog.everyChannel
import com.yonn2222.zapp.data.library.KeptTitle
import com.yonn2222.zapp.data.library.ZappDatabase
import com.yonn2222.zapp.data.profiles.ActiveProfile
import com.yonn2222.zapp.data.profiles.FIRST_PROFILE
import com.yonn2222.zapp.data.search.CatalogSearch
import com.yonn2222.zapp.data.search.OwnRowRepository
import com.yonn2222.zapp.data.settings.AppSettings
import java.io.File
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class)
class CollectionRepositoryTest {

	private val context = ApplicationProvider.getApplicationContext<Context>()
	private val database = Room.inMemoryDatabaseBuilder(context, ZappDatabase::class.java).build()
	private val activeProfile = ActiveProfile(context)
	private val settings = AppSettings(context, activeProfile)
	private val ownRows = OwnRowRepository(
		setting = settings.ownRows,
		catalogSearch = CatalogSearch(listOf(FakeCatalogSource(Broadcaster.Zdf)), { everyChannel }),
		channelFilter = { everyChannel },
		cacheFile = File(context.cacheDir, "rows.json")
	)
	private val repository = CollectionRepository(database, activeProfile, ownRows)

	@After
	fun tearDown() = database.close()

	@Test
	fun showsAreSortedByDateTitleOrHand() = runBlocking {
		val id = repository.create("Urlaub")!!
		listOf("b", "Ä", "c").forEach {
			repository.toggle(title(it), id)
			Thread.sleep(2)
		}

		assertEquals(listOf("c", "Ä", "b"), names(id))
		repository.sort(id, CollectionOrder.Title)
		assertEquals(listOf("Ä", "b", "c"), names(id))

		// new ones are in front
		repository.sort(id, CollectionOrder.Manual)
		assertEquals(listOf("c", "Ä", "b"), names(id))
		repository.move("ard:b", id, -1)
		repository.move("ard:c", id, -1)
		repository.move("ard:c", id, 1)
		assertEquals(listOf("b", "c", "Ä"), names(id))
	}

	@Test
	fun showCanBeInSeveralCollectionsAndDeletingOneKeepsTheOthers() = runBlocking {
		val holiday = repository.create("Urlaub")!!
		val later = repository.create("Später")!!
		repository.toggle(title("a"), holiday)
		repository.toggle(title("a"), later)
		ownRows.toggleCollection(holiday, "Urlaub")
		repository.rename(holiday, " Ferien ")
		assertEquals(listOf("Ferien"), ownRows.rows.value.map { it.title })

		repository.delete(holiday)

		assertEquals(listOf("Später"), collections().map { it.name })
		assertEquals(listOf("a"), names(later))
		assertTrue(ownRows.rows.value.isEmpty())
		repository.toggle(title("a"), later)
		assertTrue(names(later).isEmpty())
	}

	@Test
	fun profilesDoNotSeeOrChangeEachOthersCollections() = runBlocking {
		val id = repository.create("Urlaub")!!
		repository.toggle(title("a"), id)

		activeProfile.change("other")
		settings.reload()
		assertTrue(collections().isEmpty())
		repository.rename(id, "Fremd")
		repository.toggle(title("a"), id)
		repository.delete(id)

		activeProfile.change(FIRST_PROFILE)

		assertEquals(listOf("Urlaub"), collections().map { it.name })
		assertEquals(listOf("a"), names(id))
	}

	@Test
	fun emptyNamesAndTooManyAreRefused() = runBlocking {
		assertNull(repository.create("  "))
		repeat(MAX_COLLECTIONS) { repository.create("$it")!! }

		assertNull(repository.create("one too many"))
		assertEquals(MAX_COLLECTIONS, collections().size)
	}

	private fun title(name: String) =
		KeptTitle.of(CatalogItem(id = name, source = Broadcaster.Ard, kind = CatalogItemKind.Series, title = name))

	private suspend fun collections() = repository.getCollections().first()

	private suspend fun names(id: String) = collections().first { it.id == id }.sortedShows.map { it.title.title }
}

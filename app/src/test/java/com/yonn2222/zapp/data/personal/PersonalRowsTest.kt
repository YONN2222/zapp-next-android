package com.yonn2222.zapp.data.personal

import android.app.Application
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.yonn2222.zapp.data.catalog.Broadcaster
import com.yonn2222.zapp.data.catalog.CatalogItem
import com.yonn2222.zapp.data.catalog.CatalogItemKind
import com.yonn2222.zapp.data.catalog.CatalogRepository
import com.yonn2222.zapp.data.catalog.FakeCatalogSource
import com.yonn2222.zapp.data.catalog.HomeRowsFile
import com.yonn2222.zapp.data.catalog.JoinedRow
import com.yonn2222.zapp.data.catalog.everyChannel
import com.yonn2222.zapp.data.catalog.removeRepeatedShows
import com.yonn2222.zapp.data.catalog.testChannelTable
import com.yonn2222.zapp.data.catalog.testRowGroups
import com.yonn2222.zapp.data.catalog.testSimilarShows
import com.yonn2222.zapp.data.collections.CollectionRepository
import com.yonn2222.zapp.data.history.HistoryEntry
import com.yonn2222.zapp.data.history.HistoryRecord
import com.yonn2222.zapp.data.history.HistoryRepository
import com.yonn2222.zapp.data.library.MediathekRepository
import com.yonn2222.zapp.data.library.SavedItemRepository
import com.yonn2222.zapp.data.library.ZappDatabase
import com.yonn2222.zapp.data.profiles.ActiveProfile
import com.yonn2222.zapp.data.search.CatalogSearch
import com.yonn2222.zapp.data.search.OwnRowRepository
import com.yonn2222.zapp.data.settings.AppSettings
import java.io.File
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.joda.time.DateTime
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class)
class PersonalRowsTest {

	@get:Rule
	val temporaryFolder = TemporaryFolder()

	private val context = ApplicationProvider.getApplicationContext<Application>()
	private val database = Room.inMemoryDatabaseBuilder(context, ZappDatabase::class.java).build()
	private val activeProfile = ActiveProfile(context)
	private val settings = AppSettings(context, activeProfile)
	private val source = FakeCatalogSource(Broadcaster.Arte)
	private val ownRows = OwnRowRepository(
		settings.ownRows,
		CatalogSearch(emptyList(), { everyChannel }),
		{ everyChannel },
		File(context.cacheDir, "own_rows.json")
	)
	private val personalRows by lazy {
		PersonalRows(
			HistoryRepository(database, activeProfile, testChannelTable),
			SavedItemRepository(database, activeProfile),
			MediathekRepository(database, activeProfile),
			CollectionRepository(database, activeProfile, ownRows),
			settings,
			activeProfile,
			testSimilarShows(
				CatalogRepository(listOf(source), testRowGroups, HomeRowsFile(temporaryFolder.root), { everyChannel }),
				listOf(source),
				temporaryFolder.root
			),
			testRowGroups
		)
	}

	private val rows = listOf("crime", "comedy").map { group ->
		JoinedRow(group, group, (1..8).map { series("$group $it") }, parts = emptyList())
	}

	private fun series(name: String) = CatalogItem(name, Broadcaster.Arte, CatalogItemKind.Series, name)

	@After
	fun tearDown() = database.close()

	@Test
	fun rowsComeFromTheHistoryWithoutShowingAnythingTwice() = runBlocking {
		watch(1..5)
		source.recommendations = (1..6).map { series("Tipp $it") }

		personalRows.update(rows)

		val (forYou, because) = personalRows.rows.first()
		assertEquals("for_you", forYou.group)
		assertEquals("arte:crime 6", forYou.items.first().libraryId)
		assertEquals("because_watched", because.group)
		assertEquals("crime 1", because.title)
		assertEquals("Tipp 1", because.items.first().title)
		assertTrue(because.items.none { it in forYou.items })
	}

	@Test
	fun choiceStaysUntilAnotherShowIsFinished() = runBlocking {
		watch(1..5)
		personalRows.update(rows)
		val first = personalRows.rows.first()

		SavedItemRepository(database, activeProfile).toggle(series("crime 6"))
		personalRows.update(rows)
		assertEquals(first, personalRows.rows.first())

		watch(7..7, daysAgo = 0)
		personalRows.update(rows)
		assertTrue(personalRows.rows.first().flatMap { it.items }.none { it.title == "crime 6" || it.title == "crime 7" })
	}

	@Test
	fun noRowWithoutHistory() = runBlocking {
		watch(1..5)
		settings.remembersHistory.set(false)

		personalRows.update(rows)

		assertEquals(emptyList<JoinedRow>(), personalRows.rows.first())
	}

	@Test
	fun whatEndsSoonIsThereEvenWithoutHistory() = runBlocking {
		settings.remembersHistory.set(false)
		val film = CatalogItem(
			"film", Broadcaster.Arte, CatalogItemKind.Video, "Film", availableUntil = DateTime.now().plusDays(2)
		)
		SavedItemRepository(database, activeProfile).toggle(film)

		personalRows.update(rows)

		val row = personalRows.rows.first().single()
		assertEquals("expiring", row.group)
		assertEquals(listOf("Film"), row.items.map { it.title })
		// one is enough for this row, and it does not take the film away from the others
		val drama = JoinedRow("drama", "", listOf(film, series("a"), series("b")), parts = emptyList())
		assertEquals(listOf(1, 3), removeRepeatedShows(listOf(row, drama)).map { it.items.size })
	}

	@Test
	fun aTitleSavedLaterIsThereAtOnce() = runBlocking {
		personalRows.update(rows)
		assertEquals(emptyList<JoinedRow>(), personalRows.rows.first())

		SavedItemRepository(database, activeProfile).toggle(
			series("Film").copy(kind = CatalogItemKind.Video, availableUntil = DateTime.now().plusDays(1))
		)

		assertEquals(listOf("expiring"), personalRows.rows.first().map { it.group })
	}

	private suspend fun watch(numbers: IntRange, daysAgo: Int? = null) {
		val records = numbers.map { number ->
			val end = DateTime.now().minusDays(daysAgo ?: number)
			val entry = HistoryEntry(
				id = "entry $number",
				showId = "arte:crime $number episode",
				title = "Folge 1",
				channel = "ARTE",
				seriesId = "arte:crime $number",
				seriesTitle = "crime $number",
				genre = "crime",
				start = end.minusHours(1),
				end = end,
				share = 1.0
			)
			HistoryRecord(activeProfile.id.value, entry)
		}

		database.historyDao().add(records)
	}
}

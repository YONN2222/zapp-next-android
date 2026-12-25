package com.yonn2222.zapp.data.backup

import android.app.Application
import androidx.preference.PreferenceManager
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.google.gson.JsonObject
import com.yonn2222.zapp.data.catalog.Broadcaster
import com.yonn2222.zapp.data.catalog.CatalogItem
import com.yonn2222.zapp.data.catalog.CatalogItemKind
import com.yonn2222.zapp.data.collections.CollectionOrder
import com.yonn2222.zapp.data.follow.FollowedSeries
import com.yonn2222.zapp.data.library.MediathekRepository
import com.yonn2222.zapp.data.library.MediathekShow
import com.yonn2222.zapp.data.library.SavedItemRepository
import com.yonn2222.zapp.data.library.ZappDatabase
import com.yonn2222.zapp.data.profiles.ActiveProfile
import com.yonn2222.zapp.data.profiles.FIRST_PROFILE
import com.yonn2222.zapp.data.profiles.KidsPin
import com.yonn2222.zapp.data.profiles.ProfileStore
import com.yonn2222.zapp.data.search.MAX_OWN_ROWS
import com.yonn2222.zapp.data.search.OwnRow
import com.yonn2222.zapp.data.search.SearchFilter
import com.yonn2222.zapp.data.search.SearchRequest
import com.yonn2222.zapp.data.settings.AppSettings
import com.yonn2222.zapp.data.settings.CardSize
import com.yonn2222.zapp.data.settings.EntryOrder
import com.yonn2222.zapp.data.settings.StreamQualityBucket
import java.util.UUID
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class)
class BackupRepositoryTest {

	private val context = ApplicationProvider.getApplicationContext<Application>()
	private val database = Room.inMemoryDatabaseBuilder(context, ZappDatabase::class.java)
		.allowMainThreadQueries()
		.build()
	private val activeProfile = ActiveProfile(context)
	private val settings = AppSettings(context, activeProfile)
	private val profiles = ProfileStore(activeProfile, settings, KidsPin(context)) {}
	private val backups = BackupRepository(context, database, profiles, settings)
	private val library = MediathekRepository(database, activeProfile)
	private val file = readBackup(backupText())

	@After
	fun tearDown() = database.close()

	@Test
	fun importIntoAnEmptyAppAndExportGiveTheSameFile() = runBlocking {
		profiles.kidsPin.set("4711")
		val changes = backups.findChanges(file)
		assertEquals(listOf(3, 0), changes.map { it.newSaved })
		assertEquals(listOf(2, 0), changes.map { it.newProgress })
		assertEquals(listOf(1, 0), changes.map { it.newHistory })

		backups.import(file, changes)

		val (_, lea, mini) = profiles.profiles.value
		assertEquals(listOf("Lea", "Mini"), listOf(lea.name, mini.name))
		assertTrue(mini.isKids)
		assertEquals(setOf("crime"), settings.of(lea.id).homeRows.value.value.hiddenKeys)
		assertEquals(CardSize.Large, settings.cardSize.value.value)
		assertEquals("my_list", settings.bottomBar.value.value.keys.last())

		// the empty first profile is not part of the file
		val exported = backups.create(now = file.createdAt).let { it.copy(profiles = it.profiles.drop(1)) }
		assertEquals(comparable(backupText()), comparable(exported.toJson()))
		assertEquals(listOf("Mini"), backups.create(mini.id).profiles.map { it.name })
		assertFalse(exported.toJson().contains("4711"))
	}

	@Test
	fun sameNameIsMergedAndNewerProgressAndOwnSettingsWin() = runBlocking {
		val lea = profiles.create("lea", "red")!!
		profiles.activate(lea.id)
		settings.showsHero.set(true)
		// now, so newer than the 600 seconds of the file
		val episode = file.profiles[0].progress[0].show.copy(description = "own")
		library.setPlaybackPosition(library.persistOrUpdateShow(episode).first().id, 900_000, 5_400_000)
		SavedItemRepository(database, activeProfile).toggle(show("own"))

		// a second time there is nothing new
		repeat(2) { round ->
			val change = backups.findChanges(file).first()
			assertEquals(lea.id, change.target?.id)
			assertEquals(if (round == 0) listOf(3, 1, 1) else listOf(0, 0, 0), listOf(change.newSaved, change.newProgress, change.newHistory))
			backups.import(file, listOf(change))
		}

		val merged = backups.create(lea.id).profiles.single()
		assertEquals(2, profiles.profiles.value.size)
		assertEquals(listOf("ard:t1" to 900.0, "x1" to 1800.0), merged.progress.map { it.show.apiId to it.position })
		assertEquals("own", merged.progress[0].show.description)
		assertEquals(listOf("own", "ard:tatort", "x1", "zdf:film"), merged.saved.map { it.title.libraryId })
		assertEquals(1, merged.history.size)
		assertEquals(listOf("Lange Krimis"), merged.ownRows.map { it.name })
		assertEquals(listOf("ard:tatort", "x1"), merged.collections!!.single().shows.map { it.title.libraryId })
		assertTrue(settings.showsHero.value.value)
		assertEquals(setOf("crime"), settings.homeRows.value.value.hiddenKeys)
	}

	/** Without it a child could play a video that was saved before. */
	@Test
	fun theAgeRatingOfAShowComesBack() = runBlocking {
		val rated = show("a").copy(minimumAge = 16)
		library.setPlaybackPosition(library.persistOrUpdateShow(rated).first().id, 5_000, 10_000)
		SavedItemRepository(database, activeProfile).toggle(rated)

		import(readBackup(backups.create().toJson().replace(profiles.profiles.value[0].name, "Neu"))).getOrThrow()

		val copy = backups.create(profiles.profiles.value.last().id).profiles.single()
		assertEquals(16, copy.progress.single().show.minimumAge)
		assertEquals(16, copy.saved.single().show!!.minimumAge)
	}

	@Test
	fun childrenGetNothingOfTheClassicSearch() {
		val lea = file.profiles[0]
		val classicRow = lea.ownRows[0].let { it.copy(search = it.search!!.copy(tab = null)) }
		val classicEntry = lea.history[0].copy(showId = "x1")
		val mini = lea.copy(isKids = true, ownRows = lea.ownRows + classicRow, history = lea.history + classicEntry)

		val read = readBackup(file.copy(profiles = listOf(mini)).toJson()).profiles.single()

		assertEquals(lea.ownRows, read.ownRows)
		assertEquals(listOf("ard:tatort", "zdf:film"), read.saved.map { it.title.libraryId })
		assertEquals(listOf("ard:t1"), read.progress.map { it.show.apiId })
		assertEquals(lea.history, read.history)
		assertEquals(listOf("ard:tatort"), read.collections!!.single().shows.map { it.title.libraryId })
	}

	@Test
	fun newerProgressOfTheFileReplacesTheOwnOne() = runBlocking {
		val progress = file.profiles[0].progress[0]
		val old = progress.copy(position = 5.0, playedAt = progress.playedAt.minusMinutes(1))
		val profile = file.profiles[0].copy(name = profiles.profiles.value[0].name, progress = listOf(old))

		listOf(profile, profile.copy(progress = listOf(progress, progress))).forEach {
			val next = file.copy(profiles = listOf(it))
			backups.import(next, backups.findChanges(next))
		}

		assertEquals(listOf(600.0), backups.create().profiles.single().progress.map { it.position })
	}

	@Test
	fun knownCollectionOnlyGetsWhatIsMissing() = runBlocking {
		val profile = file.profiles[0].copy(name = profiles.profiles.value[0].name)
		val collection = profile.collections!!.single()
		val first = profile.copy(
			collections = listOf(collection.copy(name = "Eigener Name", sortOrder = CollectionOrder.Title, shows = collection.shows.take(1)))
		)

		listOf(first, profile).forEach {
			val next = file.copy(profiles = listOf(it))
			backups.import(next, backups.findChanges(next))
		}

		val merged = backups.create().profiles.single().collections!!.single()
		assertEquals("Eigener Name", merged.name)
		assertEquals(CollectionOrder.Title, merged.sortOrder)
		assertEquals(listOf("ard:tatort", "x1"), merged.shows.map { it.title.libraryId })
	}

	/** Other devices can have more than somebody may add by hand, and what is missing here is deleted there. */
	@Test
	fun ownRowsBeyondTheLimitAreKept() = runBlocking {
		val row = file.profiles[0].ownRows[0]
		fun rows(count: Int) = List(count) { row.copy(id = UUID.randomUUID().toString(), name = "$it") }
		settings.ownRows.set(rows(MAX_OWN_ROWS + 2).map { it.toOwnRow() })
		val profile = file.profiles[0].copy(name = profiles.profiles.value[0].name, ownRows = rows(3))
		val next = file.copy(profiles = listOf(profile))

		backups.import(next, backups.findChanges(next))

		assertEquals(MAX_OWN_ROWS + 5, settings.ownRows.value.value.size)
		assertTrue(settings.ownRowsChanges.value.value.values.none { it.isDeleted })
	}

	@Test
	fun withoutRoomOrPinNothingChanges() = runBlocking {
		assertTrue(import(file).exceptionOrNull() is PinMissingException)
		repeat(4) { profiles.create("$it", "red") }
		profiles.kidsPin.set("4711")
		assertTrue(import(file).exceptionOrNull() is TooManyProfilesException)

		assertEquals(5, profiles.profiles.value.size)
		assertEquals(CardSize.Normal, settings.cardSize.value.value)
		assertTrue(backups.create().profiles.all { it.saved.isEmpty() && it.history.isEmpty() })
	}

	@Test
	fun aFailureOfTheDatabaseLeavesNoNewProfiles() = runBlocking {
		profiles.kidsPin.set("4711")
		val changes = backups.findChanges(file)
		database.close()

		assertTrue(runCatching { backups.import(file, changes) }.isFailure)

		assertEquals(listOf(FIRST_PROFILE), profiles.profiles.value.map { it.id })
		assertEquals(CardSize.Normal, settings.cardSize.value.value)
	}

	@Test
	fun fieldsTheAppNoLongerKnowsAreIgnoredAndNotWrittenAgain() = runBlocking {
		val old = backupText()
			.replace("\"appearance_cardSize\"", "\"downloads_respect_restrictions\": true, \"appearance_cardSize\"")
			.replace("\"topic\": \"Hamburg\"", "\"isDownloadRestricted\": true, \"topic\": \"Hamburg\"")
		assertTrue("downloads_respect_restrictions" in old && "isDownloadRestricted" in old)
		profiles.kidsPin.set("4711")

		import(readBackup(old)).getOrThrow()

		val exported = backups.create().toJson()
		assertTrue("Hafenrundfahrt" in exported)
		assertFalse("estrict" in exported)
	}

	/** A file must not be able to write into the rest of the storage. */
	@Test
	fun onlySettingsOfTheRightTypeAreTaken() = runBlocking<Unit> {
		val foreign = JsonObject().apply {
			addProperty("profiles", "x")
			addProperty("active_profile", "x")
			addProperty("usage_consent", "granted")
			addProperty("home_hero", "no")
			addProperty("appearance_cardSize", 7)
			addProperty("player_skip", 1e300)
			addProperty("search_maxMinutes", 1e300)
			addProperty("classic_minMinutes", -5)
		}
		val profile = file.profiles[0].copy(picture = "unknown", settings = foreign, ownRows = emptyList())
		val changed = file.copy(device = foreign, profiles = listOf(profile))

		import(changed).getOrThrow()

		val lea = profiles.profiles.value.last()
		assertEquals("red", lea.picture)
		assertEquals(FIRST_PROFILE, PreferenceManager.getDefaultSharedPreferences(context).getString("active_profile", null))
		assertFalse(settings.sendsUsageNumbers.value.value)
		assertEquals(CardSize.Normal, settings.cardSize.value.value)
		settings.of(lea.id).apply {
			assertTrue(showsHero.value.value)
			assertEquals(10, skipSeconds.value.value)
			assertEquals(MOST_MINUTES, searchFilter.value.value.maxMinutes)
			assertNull(classicFilter.value.value.minMinutes)
		}
	}

	@Test
	fun everythingOfThisAppComesBack() = runBlocking<Unit> {
		val row = OwnRow("own:00000000-0000-4000-8000-0000000000ab", "Kurz", SearchRequest("a", SearchFilter(onlyWithSubtitles = true)))
		val collectionRow = OwnRow("own:00000000-0000-4000-8000-0000000000ac", "Urlaub", null, "00000000-0000-4000-8000-0000000000cc")
		val order = EntryOrder(listOf("live_now", row.key, "crime"), setOf(row.key))
		val series = listOf("a", "b").map { FollowedSeries(CatalogItem(it, Broadcaster.Ard, CatalogItemKind.Series, it)) }
		settings.apply {
			classicMode.set(true)
			mobileQuality.set(StreamQualityBucket.LOWEST)
			homeRows.set(order)
			ownRows.set(listOf(row, collectionRow))
			followedSeries.set(series)
			classicFacts.values.forEach { it.set(false) }
			searchFilter.set(SearchFilter(setOf("zdf"), minMinutes = 5, onlyWithSubtitles = true))
			skipSeconds.set(30)
		}
		val text = backups.create().toJson()
		assertTrue("own_00000000-0000-4000-8000-0000000000AB" in text)
		assertTrue("\"mobileDataUse\": \"always\"" in text && "\"classicMode\": true" in text)

		settings.mobileQuality.reset()
		val other = readBackup(text.replace(profiles.profiles.value[0].name, "Neu"))
		import(other).getOrThrow()

		settings.of(profiles.profiles.value.last().id).apply {
			assertTrue(classicMode.value.value)
			assertEquals(StreamQualityBucket.LOWEST, mobileQuality.value.value)
			assertEquals(order, homeRows.value.value)
			assertEquals(listOf(row, collectionRow), ownRows.value.value)
			assertEquals(series, followedSeries.value.value)
			assertTrue(classicFacts.values.none { it.value.value })
			assertEquals(SearchFilter(setOf("zdf"), minMinutes = 5, onlyWithSubtitles = true), searchFilter.value.value)
			assertEquals(30, skipSeconds.value.value)
		}
	}

	private suspend fun import(file: BackupFile) = runCatching { backups.import(file, backups.findChanges(file)) }

	private fun show(id: String) = MediathekShow(apiId = id, title = id, channel = "ARD", videoUrl = "https://example.org/a.mp4")
}

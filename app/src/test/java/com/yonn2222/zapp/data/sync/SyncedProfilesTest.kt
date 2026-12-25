package com.yonn2222.zapp.data.sync

import android.app.Application
import com.yonn2222.zapp.data.profiles.FIRST_PROFILE
import com.yonn2222.zapp.data.profiles.MAX_PROFILES
import com.yonn2222.zapp.data.library.MediathekShow
import com.yonn2222.zapp.data.library.SavedTitle
import com.yonn2222.zapp.data.search.SearchQuery
import com.yonn2222.zapp.data.settings.EntryOrder
import com.yonn2222.zapp.data.settings.StartPage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.joda.time.DateTime
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class)
class SyncedProfilesTest {

	private val cloud = FakeCloud()
	private val phone = TestDevice("phone", cloud)
	private val television = TestDevice("television", cloud)

	@Before
	fun setUp() = Dispatchers.setMain(Dispatchers.Unconfined)

	@After
	fun tearDown() {
		listOf(phone, television).forEach { it.close() }
		Dispatchers.resetMain()
	}

	@Test
	fun newProfilesAppearOnTheOtherDeviceWithNameAndPicture() = runBlocking {
		connectBoth()
		val lea = phone.profiles.create("Lea", "king")!!
		phone.profiles.activate(lea.id)
		phone.toggle("a")
		phone.sync()
		television.sync()

		val copy = television.profiles.profiles.value.single { it.name == "Lea" }
		assertEquals("king", copy.picture)
		television.profiles.activate(copy.id)
		assertEquals(listOf("ard:a"), television.savedIds())

		television.profiles.update(copy.id, "Lena", "elf")
		assertTrue(television.sync.hasNewChanges())
		television.sync()
		phone.sync()

		// the unused first profile is gone on both
		listOf(phone, television).forEach { device ->
			assertEquals(listOf("Lena" to "elf"), device.profiles.profiles.value.map { it.name to it.picture })
		}
	}

	@Test
	fun profilesOfTheSameNameAreJoinedAlsoIfBothAreCreatedLater() = runBlocking {
		connectBoth()
		listOf(phone, television).forEach { it.sync() }
		listOf(phone to "Lea", television to "lea ").forEach { (device, name) ->
			device.profiles.activate(device.profiles.create(name, "king")!!.id)
		}
		phone.toggle("a")
		television.toggle("b")

		listOf(phone, television, phone).forEach { it.sync() }

		listOf(phone, television).forEach { device ->
			assertEquals(1, device.profiles.profiles.value.size)
			assertEquals(setOf("ard:a", "ard:b"), device.savedIds().toSet())
		}
	}

	@Test
	fun aNewDeviceDoesNotBringItsEmptyProfileAlong() = runBlocking {
		phone.profiles.update(FIRST_PROFILE, "Lea", "king")
		phone.toggle("a")
		phone.createProfile("Mini", "elf", "b")
		phone.connect().sync()

		val firstTime = television.sync.findProfiles(testAccount)
		val leaId = firstTime.choices.single { "Lea" in firstTime.file.profiles.getValue(it).toString() }
		assertEquals(2, firstTime.choices.size)
		television.sync.connect(testAccount, emptySet(), leaId to firstTime.file.profiles.getValue(leaId).profileEntry!!)
		television.sync()
		phone.sync()

		listOf(phone, television).forEach { device ->
			assertEquals(listOf("Lea", "Mini"), device.profiles.profiles.value.map { it.name })
			assertEquals(FIRST_PROFILE, device.profiles.activeId.value)
			assertEquals(listOf("ard:a"), device.savedIds())
		}
	}

	@Test
	fun twoEmptyDevicesWriteNothingAndTheFirstEntryIsShared() = runBlocking {
		connectBoth()
		listOf(phone, television).forEach { assertNull(it.sync()) }
		assertNull(cloud.text)
		assertFalse(phone.sync.hasNewChanges())
		phone.profiles.create("Gast", "red")
		assertFalse(phone.sync.hasNewChanges())

		phone.toggle("a")
		assertTrue(phone.sync.hasNewChanges())
		listOf(phone, television).forEach { it.sync() }

		assertEquals(listOf("ard:a"), television.savedIds())
		assertEquals(1, television.profiles.profiles.value.size)
	}

	/** It can not go while somebody uses it, but nobody has to delete it by hand. */
	@Test
	fun theUnusedProfileGoesAsSoonAsAnotherIsOpen() = runBlocking {
		connectBoth()
		television.sync()
		phone.profiles.update(FIRST_PROFILE, "Lea", "king")
		phone.toggle("a")
		phone.sync()
		television.sync()
		assertEquals(2, television.profiles.profiles.value.size)

		television.profiles.activate(television.profiles.profiles.value.last().id)
		television.sync()

		assertEquals(listOf("Lea"), television.profiles.profiles.value.map { it.name })
		phone.sync()
		assertEquals(listOf("Lea"), phone.profiles.profiles.value.map { it.name })
	}

	/** Nobody knows for which age the videos of the classic search are. */
	@Test
	fun aKidsProfileGetsNothingOfTheClassicSearch() = runBlocking {
		connectBoth()
		listOf(phone, television).forEach { it.profiles.kidsPin.set("4711") }
		phone.createProfile("Mini", "elf", "kika", isKids = true)
		phone.sync()
		val value = "{\"show\":{\"id\":\"x1\",\"topic\":\"\",\"title\":\"x\",\"channel\":\"NDR\",\"url_video\":\"https://example.org/a.mp4\"," +
			"\"timestamp\":0,\"size\":0,\"filmlisteTimestamp\":0},\"savedAt\":\"2026-12-24T20:00:00Z\"}"
		cloud.put(cloud.text!!.replace("\"saved\":{", "\"saved\":{\"x1\":{\"changedAt\":5,\"changedBy\":\"x\",\"value\":$value},"))

		television.sync()

		television.profiles.activate(television.profiles.profiles.value.last().id)
		assertEquals(listOf("ard:kika"), television.savedIds())
		assertTrue("\"x1\"" in cloud.text!!)
	}

	@Test
	fun aDeletedProfileDisappearsEverywhereWithItsData() = runBlocking {
		connectBoth()
		listOf(phone, television).forEach { it.toggle("own") }
		val lea = phone.createProfile("Lea", "king", "x")
		listOf(phone, television).forEach { it.sync() }

		phone.profiles.delete(lea.id)
		assertTrue(phone.sync.hasNewChanges())
		phone.sync()
		// a change on the television that is not in the file yet does not bring it back
		television.profiles.update(television.profiles.profiles.value.last().id, "Lena", "elf")
		television.sync()
		phone.sync()

		listOf(phone, television).forEach { assertEquals(listOf(FIRST_PROFILE), it.profiles.profiles.value.map { it.id }) }
		assertFalse("Lena" in cloud.text!!)
		listOf(phone, television).forEach { assertFalse(it.sync.hasNewChanges()) }
	}

	@Test
	fun theOpenProfileIsNeverTakenAway() = runBlocking {
		connectBoth()
		listOf(phone, television).forEach { it.toggle("own") }
		val lea = phone.createProfile("Lea", "king", "x")
		listOf(phone, television).forEach { it.sync() }
		val copy = television.profiles.profiles.value.last()
		television.profiles.activate(copy.id)
		television.toggle("a")

		phone.profiles.delete(lea.id)
		phone.sync()
		repeat(2) { television.sync() }

		assertEquals(listOf("ard:a", "ard:x"), television.savedIds())
		assertEquals(setOf(copy.id), television.state.onlyHere.value.value)
		assertFalse("ard:a" in cloud.text!!)

		// the user wants it back everywhere
		television.state.setSynced(copy.id, isSynced = true)
		television.sync()
		phone.sync()
		assertEquals("Lea", phone.profiles.profiles.value.last().name)
	}

	@Test
	fun aKidsProfileWithoutAPinArrivesLocked() = runBlocking {
		connectBoth()
		phone.profiles.kidsPin.set("4711")
		phone.createProfile("Mini", "elf", "x", isKids = true)
		phone.sync()

		television.sync()

		val mini = television.profiles.profiles.value.last()
		assertTrue(mini.isKids)
		assertTrue(television.profiles.needsNewPin(mini.id))
		assertFalse(television.profiles.activate(mini.id))
		assertFalse("4711" in cloud.text!!)
	}

	@Test
	fun aProfileOnlyForThisDeviceStaysOut() = runBlocking {
		phone.toggle("own")
		val secret = phone.createProfile("Geheim", "black", "x")
		phone.connect(onlyHere = setOf(secret.id)).sync()
		television.connect().sync()

		assertFalse("Geheim" in cloud.text!!)
		assertEquals(1, television.profiles.profiles.value.size)

		// the same name comes from another device, but it is neither joined nor added
		television.createProfile("Geheim", "red", "y")
		television.sync()
		phone.sync()
		assertEquals(listOf("black"), phone.profiles.profiles.value.filter { it.name == "Geheim" }.map { it.picture })
		assertFalse(phone.sync.hasNewChanges())
	}

	@Test
	fun withoutRoomTheOthersAreStillSynced(): Unit = runBlocking {
		connectBoth()
		phone.createProfile("Lea", "king", "x")
		phone.toggle("a")
		repeat(MAX_PROFILES - 1) { television.profiles.create("Gast $it", "red") }
		phone.sync()

		assertEquals(SyncProblem.TooManyProfiles, television.sync())

		assertEquals(MAX_PROFILES, television.profiles.profiles.value.size)
		assertEquals(listOf("ard:a"), television.savedIds())
		assertTrue("Lea" in cloud.text!!)

		// the message stays without loading the file again, and with room the profile arrives
		assertEquals(SyncProblem.TooManyProfiles, television.sync())
		assertEquals("If-None-Match", cloud.requests.last().headers.names().find { it == "If-None-Match" })
		television.profiles.delete(television.profiles.profiles.value.last().id)
		assertNull(television.sync())
		assertEquals("Lea", television.profiles.profiles.value.last().name)
	}

	/** For example made with a clock that was years behind, or never sent until now. */
	@Test
	fun aVeryOldDeletionStillReachesEveryDevice() = runBlocking {
		connectBoth()
		phone.toggle("a")
		listOf(phone, television).forEach { it.sync() }
		phone.toggle("a")
		phone.sync()
		listOf(phone, television).forEach { device ->
			device.database.openHelper.writableDatabase
				.execSQL("UPDATE SyncChange SET changedAt = 1000 + isDeleted WHERE entryId = 'ard:a'")
		}
		cloud.put(cloud.text!!.replace(Regex("(\"ard:a\":\\{\"changedAt\":)\\d+"), "$11001"))

		repeat(2) { listOf(phone, television).forEach { assertNull(it.sync()) } }

		assertTrue("\"ard:a\":{\"changedAt\":1001" in cloud.text!!)
		listOf(phone, television).forEach { assertEquals(emptyList<String>(), it.savedIds()) }
	}

	@Test
	fun aNewFileDoesNotBringADeletedProfileBack() = runBlocking {
		connectBoth()
		listOf(phone, television).forEach { it.toggle("own") }
		val lea = phone.createProfile("Lea", "king", "x")
		listOf(phone, television).forEach { it.sync() }
		phone.profiles.delete(lea.id)
		phone.sync()

		cloud.delete()
		listOf(phone, television, phone).forEach { it.sync() }

		listOf(phone, television).forEach { assertEquals(1, it.profiles.profiles.value.size) }
	}

	@Test
	fun switchingAProfileOnAgainNeverDeletesIt() = runBlocking {
		connectBoth()
		listOf(phone, television).forEach { it.toggle("own") }
		val lea = phone.createProfile("Lea", "king", "x")
		listOf(phone, television).forEach { it.sync() }
		val copy = television.profiles.profiles.value.last()
		television.state.setSynced(copy.id, isSynced = false)
		phone.profiles.delete(lea.id)
		listOf(phone, television).forEach { it.sync() }

		television.state.setSynced(copy.id, isSynced = true)
		assertTrue(television.sync.hasNewChanges())
		listOf(television, phone).forEach { it.sync() }

		listOf(phone, television).forEach { assertEquals("Lea", it.profiles.profiles.value.last().name) }
		assertEquals(copy.id, television.profiles.profiles.value.last().id)
		assertFalse(television.sync.hasNewChanges())
		// the old one stays deleted next to the new one
		val profiles = readSyncFile(cloud.text!!).profiles.values
		assertEquals(listOf(1, 2), listOf(profiles.count { it.isDeleted }, profiles.count { !it.isDeleted }))
	}

	@Test
	fun aProfileDeletedDuringItsFirstSyncStaysDeleted() = runBlocking {
		connectBoth()
		phone.toggle("own")
		val lea = phone.createProfile("Lea", "king", "x")
		cloud.beforeWrite = {
			cloud.beforeWrite = {}
			phone.profiles.delete(lea.id)
		}

		repeat(2) { phone.sync() }
		television.sync()

		listOf(phone, television).forEach { assertEquals(1, it.profiles.profiles.value.size) }
		assertFalse("Lea" in cloud.text!!)
	}

	/** At every moment of the sync that opens settings, also before anybody knows its id in the file. */
	@Test
	fun aProfileDeletedWhileItIsPreparedStaysDeleted() = runBlocking {
		phone.connect().toggle("own")
		phone.sync()
		var moment = 0
		var isDeleted = true

		while (isDeleted) {
			val lea = phone.createProfile("Lea $moment", "king", "x")
			var countdown = moment
			isDeleted = false
			phone.beforeSettings = {
				if (countdown-- == 0) {
					isDeleted = true
					phone.profiles.delete(lea.id)
				}
			}
			phone.sync()
			phone.beforeSettings = {}
			phone.profiles.delete(lea.id)
			phone.sync()

			assertEquals("$moment", listOf(FIRST_PROFILE), phone.profiles.profiles.value.map { it.id })
			assertFalse("$moment", "Lea" in cloud.text!!)
			moment += 15
		}
		assertTrue("$moment", moment > 100)
	}

	@Test
	fun aNewProfileWithTheNameOfADeletedOneIsKept() = runBlocking {
		connectBoth()
		listOf(phone, television).forEach { it.toggle("own") }
		val old = phone.createProfile("Lea", "king", "old")
		listOf(phone, television).forEach { it.sync() }

		phone.profiles.delete(old.id)
		val new = phone.createProfile("Lea", "elf", "new")
		// the panel does not offer the deleted one either
		val firstTime = phone.sync.findProfiles(testAccount)
		assertEquals(setOf(FIRST_PROFILE), firstTime.links.keys)
		assertFalse("Lea" in firstTime.file.toJson())
		listOf(phone, television).forEach { it.sync() }

		assertEquals(listOf(FIRST_PROFILE, new.id), phone.profiles.profiles.value.map { it.id })
		assertTrue(phone.state.onlyHere.value.value.isEmpty())
		listOf(phone, television).forEach { device ->
			assertEquals("elf", device.profiles.profiles.value.last().picture)
			device.profiles.activate(device.profiles.profiles.value.last().id)
			assertEquals(listOf("ard:new"), device.savedIds())
		}
	}

	@Test
	fun signingInAgainKeepsWhatWasDeletedMeanwhile() = runBlocking {
		phone.connect().toggle("a")
		phone.toggle("b")
		val lea = phone.createProfile("Lea", "king", "x")
		phone.sync()
		phone.toggle("a")
		phone.profiles.delete(lea.id)

		listOf("https://CLOUD.example.org:443/remote.php/dav/files/lea", testAccount.folderUrl).forEach { url ->
			phone.connect(account = SyncAccount(url, "lea", "app-password"))
		}
		phone.sync()

		assertEquals(listOf("ard:b"), phone.savedIds())
		assertEquals(1, phone.profiles.profiles.value.size)
		assertFalse("Lea" in cloud.text!!)
	}

	/** Some servers have the same address for every user. */
	@Test
	fun anotherUserGetsNothingOfTheDeletionsOfTheFirstOne() = runBlocking {
		phone.connect().toggle("a")
		val lea = phone.createProfile("Lea", "king", "x")
		phone.sync()
		val file = cloud.text!!
		phone.toggle("a")
		phone.profiles.delete(lea.id)

		phone.connect(account = SyncAccount(testAccount.folderUrl, "tom", "app-password"))

		assertTrue(phone.state.deletedProfiles.value.value.isEmpty() && phone.state.links.value.value.isEmpty())
		cloud.user = "tom"
		assertNull(phone.sync())
		assertEquals(listOf("ard:a"), phone.savedIds())
		assertEquals(readSyncFile(file).profiles.keys, readSyncFile(cloud.text!!).profiles.filterValues { !it.isDeleted }.keys)
	}

	@Test
	fun theSameNextcloudFolderIsTheSameAccountForEveryNameOfTheUser() {
		val nextcloud = "https://cloud.example.org/"
		val stored = StoredAccount(testAccount.folderUrl, "lea", "", nextcloud)
		fun account(name: String, url: String?) = SyncAccount(testAccount.folderUrl.dropLast(1), name, "", url)

		assertTrue(account("lea@example.org", nextcloud).isSamePlace(stored))
		assertTrue(account("lea@example.org", null).isSamePlace(stored))
		assertFalse(account("tom", null).isSamePlace(stored.copy(nextcloudUrl = null)))
		assertFalse(SyncAccount("${nextcloud}remote.php/dav/files/tom", "lea", "", nextcloud).isSamePlace(stored))
	}

	@Test
	fun anEmptyProfileSwitchedOnAgainIsNotSyncedForEver() = runBlocking {
		phone.connect().toggle("a")
		val guest = phone.profiles.create("Gast", "red")!!
		phone.state.setSynced(guest.id, isSynced = false)
		phone.state.setSynced(guest.id, isSynced = true)

		phone.sync()

		assertFalse(phone.sync.hasNewChanges())
	}

	@Test
	fun aProfileSwitchedOffForAWhileStaysTheSame() = runBlocking {
		connectBoth()
		listOf(phone, television).forEach { it.toggle("own") }
		phone.createProfile("Lea", "king", "x")
		listOf(phone, television).forEach { it.sync() }
		val copy = television.profiles.profiles.value.last()
		television.state.setSynced(copy.id, isSynced = false)
		phone.profiles.update(phone.profiles.profiles.value.last().id, "Lena", "elf")
		listOf(phone, television).forEach { it.sync() }

		television.state.setSynced(copy.id, isSynced = true)
		television.sync()

		assertEquals("Lena", television.profiles.profiles.value.last().name)
		assertEquals(2, readSyncFile(cloud.text!!).profiles.size)
	}

	@Test
	fun aFirstProfileThatWasUsedNeverDisappears() = runBlocking {
		val uses = listOf<suspend () -> Unit>(
			{
				television.watch("ard:1", 0)
				television.library.addDownload(television.library.getPersistedShowByApiId("ard:1").first()!!.id)
			},
			{ television.database.searchDao().saveQuery(SearchQuery(FIRST_PROFILE, "krimi", DateTime.now())) },
			{ television.settings.homeRows.set(EntryOrder(listOf("new"))) }
		)
		phone.profiles.update(FIRST_PROFILE, "Lea", "king")
		phone.toggle("a")
		phone.connect().sync()
		val reader = SyncReader(television.database, television.settings, "tv")
		val first = television.profiles.profiles.value.first()
		// only noted by the app itself
		television.settings.lastOpenedPage.set(StartPage.Live)
		assertTrue(reader.describe(first, reader.read(first)).isUnused)

		uses.forEach { use ->
			use()
			assertFalse(reader.describe(first, reader.read(first)).isUnused)
			television.database.clearAllTables()
			television.activeProfile.preferencesOf(FIRST_PROFILE).edit().clear().commit()
		}
		uses.last()()
		television.connect().sync()
		television.profiles.activate(television.profiles.profiles.value.last().id)
		television.sync()

		assertEquals(2, television.profiles.profiles.value.size)
	}

	@Test
	fun aProfileThatDoesNotSayForWhomItIsStaysOut() = runBlocking {
		phone.createProfile("Mini", "elf", "x")
		phone.connect().sync()
		cloud.put(cloud.text!!.replace("\"isKids\":false", "\"isKids\":\"true\""))

		assertNull(television.connect().sync())

		assertEquals(1, television.profiles.profiles.value.size)
		assertTrue("Mini" in cloud.text!!)
	}

	@Test
	fun ownEntriesAKidsProfileMayNotHaveAreSentOnce() = runBlocking {
		phone.profiles.kidsPin.set("4711")
		phone.connect()
		val mini = phone.createProfile("Mini", "elf", "x", isKids = true)
		val show = MediathekShow(apiId = "x1", title = "x", channel = "NDR", videoUrl = "https://example.org/a.mp4")
		phone.database.savedTitleDao().add(listOf(SavedTitle(mini.id, "x1", DateTime.now(), 2, item = null, show)))

		phone.sync()

		assertFalse(phone.sync.hasNewChanges())
	}

	@Test
	fun aNewProfileKeepsItsIdEvenIfNoAnswerArrives() = runBlocking {
		phone.connect().toggle("a")
		cloud.hasFolder = true
		cloud.nextCodes += listOf(null, 500)
		phone.sync()
		val id = phone.state.links.value.value.getValue(FIRST_PROFILE)
		phone.profiles.update(FIRST_PROFILE, "Lea", "king")

		phone.sync()

		assertEquals(setOf(id), readSyncFile(cloud.text!!).profiles.keys)
	}

	private fun connectBoth() = listOf(phone, television).forEach { it.connect() }
}

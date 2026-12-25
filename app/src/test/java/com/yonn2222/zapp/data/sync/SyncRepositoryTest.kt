package com.yonn2222.zapp.data.sync

import android.app.Application
import com.google.gson.JsonParser
import com.yonn2222.zapp.BuildConfig
import com.yonn2222.zapp.data.backup.comparable
import com.yonn2222.zapp.data.collections.CollectionOrder
import com.yonn2222.zapp.data.follow.FollowedSeries
import com.yonn2222.zapp.data.follow.followedSeriesLock
import com.yonn2222.zapp.data.history.HistoryEntry
import com.yonn2222.zapp.data.history.HistoryRecord
import com.yonn2222.zapp.data.library.KeptTitle
import com.yonn2222.zapp.data.library.MediathekShow
import com.yonn2222.zapp.data.profiles.FIRST_PROFILE
import com.yonn2222.zapp.data.search.SearchRequest
import java.util.concurrent.CountDownLatch
import kotlin.concurrent.thread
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
class SyncRepositoryTest {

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
	fun bothDevicesHaveEverythingAfterwardsAndThenNothingChangesAnyMore() = runBlocking {
		phone.toggle("tatort")
		phone.watch("ard:1", 100_000)
		phone.settings.followedSeries.set(listOf(FollowedSeries(series("a"), listOf("known"))))
		val collectionId = phone.collections.create("Urlaub")!!
		phone.collections.toggle(KeptTitle.of(series("strand")), collectionId)
		phone.collections.sort(collectionId, CollectionOrder.Manual)
		phone.ownRows.toggleCollection(collectionId, "Urlaub")
		television.toggle("polizeiruf")
		television.watch("ard:2", 200_000)
		television.database.historyDao().add(listOf(historyRecord("00000000-0000-4000-8000-0000000000ab")))
		television.ownRows.save("Krimis", SearchRequest("krimi"))
		connectBoth()

		assertNull(phone.sync())
		assertNull(television.sync())
		assertNull(phone.sync())

		assertEquals(phone.content(), television.content())
		assertEquals(setOf("ard:polizeiruf", "ard:tatort"), phone.savedIds().toSet())
		assertEquals(phone.savedIds(), television.savedIds())
		assertEquals(mapOf("ard:1" to 100_000L, "ard:2" to 200_000L), television.progress())
		assertEquals(setOf("Urlaub", "Krimis"), phone.ownRows.rows.value.map { it.title }.toSet())
		val collection = television.collections.getCollections().first().single()
		assertEquals(listOf("ard:strand"), collection.shows.map { it.libraryId })
		assertEquals(CollectionOrder.Manual, collection.sortOrder)
		assertEquals(1, phone.database.historyDao().getAll(FIRST_PROFILE).first().size)
		// the worker of the television still has to learn the episodes, the one of the phone knows them
		assertNull(television.settings.followedSeries.value.value.single().knownEpisodeIds)
		assertEquals(listOf("known"), phone.settings.followedSeries.value.value.single().knownEpisodeIds)

		val writeCount = cloud.writeCount
		repeat(2) { listOf(phone, television).forEach { it.sync() } }
		assertEquals(writeCount, cloud.writeCount)
		assertFalse(phone.sync.hasNewChanges() || television.sync.hasNewChanges())
	}

	@Test
	fun withoutChangesTheFileIsNotLoadedAgain() = runBlocking {
		phone.connect().toggle("a")
		phone.sync()
		cloud.requests.clear()

		assertNull(phone.sync())
		assertEquals(listOf("\"1\""), cloud.requests.map { it.header("If-None-Match") })

		// something new here needs the file, and something new there arrives
		phone.toggle("b")
		phone.sync()
		assertEquals(listOf("GET", "GET", "PUT"), cloud.requests.map { it.method })
		assertNull(cloud.requests[1].header("If-None-Match"))
		television.connect().sync()
		television.toggle("c")
		television.sync()
		phone.sync()
		assertEquals(setOf("ard:a", "ard:b", "ard:c"), phone.savedIds().toSet())

		// a file that is gone comes back
		television.sync.disconnect(deletesFile = true)
		phone.sync()
		assertTrue("ard:c" in cloud.text!!)
	}

	@Test
	fun deletionsReachTheOtherDeviceAndTheLastChangeWins() = runBlocking {
		connectBoth()
		listOf("a", "b").forEach { phone.toggle(it) }
		phone.watch("ard:1", 100_000)
		phone.sync()
		television.sync()

		television.toggle("a")
		television.library.resetPlaybackPosition("ard:1")
		assertTrue(television.sync.hasNewChanges())
		// later than on the television, but synced before
		phone.toggle("b")
		phone.watch("ard:1", 300_000)
		phone.sync()
		television.sync()
		phone.sync()

		assertEquals(emptyList<String>(), phone.savedIds())
		assertEquals(emptyList<String>(), television.savedIds())
		assertEquals(mapOf("ard:1" to 300_000L), television.progress())

		phone.toggle("a")
		phone.sync()
		television.sync()
		assertEquals(listOf("ard:a"), television.savedIds())
	}

	@Test
	fun aChangeAlwaysWinsAgainstWhatTheDeviceHadBeforeEvenIfItsClockIsBehind() = runBlocking {
		connectBoth()
		phone.toggle("a")
		phone.sync()
		// as if the clock of the phone was a year ahead
		val ahead = System.currentTimeMillis() + 365L * 24 * 3600 * 1000
		cloud.put(cloud.text!!.replace(Regex("(\"ard:a\":\\{\"changedAt\":)\\d+"), "$1$ahead"))
		television.sync()

		television.toggle("a")
		television.sync()
		phone.sync()

		assertEquals(emptyList<String>(), phone.savedIds())
	}

	@Test
	fun theFirstTimeNothingIsLostOnAnySide() = runBlocking {
		phone.toggle("a")
		phone.toggle("b")
		phone.connect().sync()
		phone.toggle("a")
		phone.sync()
		// was saved before the phone has deleted it, and "b" was deleted here without a connection
		television.database.openHelper.writableDatabase.execSQL("DELETE FROM SyncChange")
		television.toggle("b")
		television.toggle("b")
		television.toggle("a")
		television.database.openHelper.writableDatabase.execSQL("UPDATE SyncChange SET changedAt = 5 WHERE entryId = 'ard:a'")

		television.connect().sync()
		phone.sync()

		assertEquals(setOf("ard:a", "ard:b"), television.savedIds().toSet())
		assertEquals(setOf("ard:a", "ard:b"), phone.savedIds().toSet())
	}

	@Test
	fun anotherDeviceThatIsFasterIsNotOverwritten() = runBlocking {
		connectBoth()
		phone.toggle("a")
		television.toggle("b")
		// both have seen that there is no file
		cloud.beforeWrite = {
			cloud.beforeWrite = {}
			runBlocking { television.sync() }
		}

		assertNull(phone.sync())
		television.sync()

		assertEquals(setOf("ard:a", "ard:b"), phone.savedIds().toSet())
		assertEquals(phone.content(), television.content())
		assertEquals(1, readSyncFile(cloud.text!!).profiles.size)
	}

	@Test
	fun afterThreeTriesItGivesUp() = runBlocking {
		phone.connect().toggle("a")
		phone.sync()
		phone.toggle("b")
		cloud.beforeWrite = { cloud.put(cloud.text!!) }
		cloud.requests.clear()

		assertEquals(SyncProblem.Busy, phone.sync())
		assertEquals(3, cloud.requests.count { it.method == "PUT" })
		assertTrue(phone.sync.hasNewChanges())
	}

	@Test
	fun whatTheUserChangesMeanwhileStays() = runBlocking {
		connectBoth()
		phone.toggle("a")
		phone.sync()
		television.toggle("b")
		cloud.beforeWrite = {
			cloud.beforeWrite = {}
			runBlocking {
				television.toggle("b")
				television.toggle("c")
			}
		}

		television.sync()

		assertEquals(setOf("ard:a", "ard:c"), television.savedIds().toSet())
		assertTrue(television.sync.hasNewChanges())
		television.sync()
		phone.sync()
		assertEquals(television.savedIds(), phone.savedIds())
	}

	@Test
	fun brokenForeignAndNewerFilesAreNeverOverwritten() = runBlocking {
		phone.connect().toggle("a")
		val files = mapOf(
			"" to SyncProblem.Broken,
			"{\"format\":\"zapp-sync\",\"version\":1,\"profiles\":{\"P\":" to SyncProblem.Broken,
			"{\"format\":\"zapp-backup\",\"version\":1,\"profiles\":[]}" to SyncProblem.Broken,
			"{\"format\":\"zapp-sync\",\"version\":2,\"profiles\":{}}" to SyncProblem.Newer
		)

		files.forEach { (text, problem) ->
			cloud.put(text)
			assertEquals(text, problem, phone.sync())
			assertEquals(text, cloud.text)
		}
	}

	@Test
	fun whatThisVersionCanNotReadStaysInTheFile() = runBlocking {
		phone.connect().toggle("a")
		phone.sync()
		val unknown = "\"future:1\":{\"changedAt\":7,\"changedBy\":\"x\",\"value\":" +
			"{\"item\":{\"id\":\"1\",\"source\":\"future\",\"kind\":\"series\",\"title\":\"Neu\"},\"savedAt\":\"2026-12-24T20:00:00Z\"}}"
		val damaged = "\"ard:x\":{\"changedAt\":7,\"changedBy\":\"x\",\"value\":{\"item\":[]}}"
		cloud.put(cloud.text!!.replace("\"saved\":{", "\"playlists\":{$unknown},\"saved\":{$unknown,$damaged,"))
		phone.toggle("b")

		assertNull(phone.sync())

		assertEquals(listOf("ard:b", "ard:a"), phone.savedIds())
		val lists = readSyncFile(cloud.text!!).profiles.values.single()
		assertEquals(setOf("future:1", "ard:x", "ard:a", "ard:b"), lists.getValue(SAVED).keys)
		assertEquals("future", lists.getValue("playlists").getValue("future:1").value!!["item"].asJsonObject.text("source"))
	}

	@Test
	fun threeRefusedSignInsStopItUntilTheUserActs() = runBlocking {
		phone.connect()
		cloud.nextCodes += List(4) { 401 }

		repeat(5) { day ->
			phone.currentMillis = { System.currentTimeMillis() + day * 25L * 3600 * 1000 }
			phone.sync.sync(isAskedByUser = false)
		}
		assertEquals(SyncProblem.SignIn, phone.problem)
		assertEquals(3, cloud.requests.size)

		assertEquals(SyncProblem.SignIn, phone.sync())
		assertNull(phone.sync())
	}

	@Test
	fun afterEveryFailureItWaitsLonger() = runBlocking {
		phone.connect()
		cloud.nextCodes += List(20) { 503 }
		val start = System.currentTimeMillis()

		val triedAfter = (0..300 step 5).filter { minute ->
			phone.currentMillis = { start + minute * 60_000L }
			val count = cloud.requests.size
			phone.sync.sync(isAskedByUser = false)
			cloud.requests.size > count
		}
		assertEquals(listOf(0, 15, 45, 105, 225), triedAfter)

		// the user never waits, and afterwards everything is as before
		cloud.nextCodes.clear()
		assertNull(phone.sync())
		val count = cloud.requests.size
		phone.sync.sync(isAskedByUser = false)
		assertEquals(count + 1, cloud.requests.size)
	}

	@Test
	fun aFullCloudDoesNotKeepTheChangesOfOthersAway() = runBlocking {
		connectBoth()
		phone.toggle("a")
		phone.sync()
		television.toggle("b")
		television.createProfile("Lea", "king", "x")
		cloud.nextCodes += listOf(null, 507)

		assertEquals(SyncProblem.Full, television.sync())
		assertEquals(setOf("ard:b"), television.savedIds().toSet())
		television.sync()
		phone.toggle("c")
		phone.sync()
		television.toggle("b")
		cloud.nextCodes += listOf(null, 507)
		assertEquals(SyncProblem.Full, television.sync())

		// "c" is there, and the own change still has to be sent
		assertEquals(setOf("ard:a", "ard:c"), television.savedIds().toSet())
		assertTrue(television.sync.hasNewChanges())
		television.sync()
		phone.sync()
		assertEquals(setOf("ard:a", "ard:c"), phone.savedIds().toSet())
		listOf(phone, television).forEach { assertEquals(2, it.profiles.profiles.value.size) }
	}

	@Test
	fun aCollectionComesBackWithItsShows() = runBlocking {
		connectBoth()
		val id = phone.collections.create("Urlaub")!!
		listOf("a", "b").forEach { phone.collections.toggle(KeptTitle.of(series(it)), id) }
		listOf(phone, television).forEach { it.sync() }

		phone.collections.delete(id)
		phone.sync()
		assertTrue("ard:b" in cloud.text!!)
		assertFalse(phone.sync.hasNewChanges())
		Thread.sleep(3)
		television.collections.rename(id, "Ferien")
		listOf(television, phone, television).forEach { it.sync() }

		listOf(phone, television).forEach { device ->
			val collection = device.collections.getCollections().first().single()
			assertEquals("Ferien", collection.name)
			assertEquals(setOf("ard:a", "ard:b"), collection.shows.map { it.libraryId }.toSet())
		}
		television.collections.delete(id)
		listOf(television, phone).forEach { it.sync() }
		assertEquals(0, phone.collections.getCollections().first().size)
	}

	@Test
	fun impossibleTimesAndHugeEntriesNeverStopTheApp() = runBlocking {
		phone.connect().toggle("a")
		phone.sync()
		val item = "\"item\":{\"id\":\"%s\",\"source\":\"ard\",\"kind\":\"series\",\"title\":\"%s\"}"
		val times = listOf("1970-01-01T00:00:00Z", "1969-01-01T00:00:00Z", "9999-01-01T00:00:00Z", "gestern", "")
		val entries = times.mapIndexed { index, time ->
			"\"ard:$index\":{\"changedAt\":7,\"changedBy\":\"x\",\"value\":{${item.format(index, "x")},\"savedAt\":\"$time\"}}"
		} + "\"ard:huge\":{\"changedAt\":7,\"changedBy\":\"x\",\"value\":{${item.format("huge", "x".repeat(3_000_000))},\"savedAt\":\"2026-12-24T20:00:00Z\"}}"
		cloud.put(cloud.text!!.replace("\"saved\":{", "\"saved\":{${entries.joinToString(",")},"))

		assertNull(phone.sync())

		assertEquals(setOf("ard:a", "ard:0", "ard:1", "ard:2"), phone.savedIds().toSet())
		phone.toggle("b")
		phone.sync()
		assertEquals(8, readSyncFile(cloud.text!!).profiles.values.single().getValue(SAVED).size)
	}

	@Test
	fun aNewerAppReadsWhatTheOldOneDidNotUnderstand() = runBlocking {
		phone.connect().toggle("a")
		phone.sync()
		// as if the old app had only understood a part of the title
		phone.database.openHelper.writableDatabase.execSQL("UPDATE SavedTitle SET savedAt = 5")
		phone.sync()
		assertEquals(5, phone.savedMillis())

		val otherVersion = BuildConfig.VERSION_CODE + 1
		phone.state.lastApp.set(otherVersion)
		phone.state.seenVersion = phone.state.seenVersion!!.copy(app = otherVersion)
		phone.sync()

		assertTrue(phone.savedMillis() > 5)
		assertFalse(phone.state.isUpdated)
	}

	@Test
	fun changingAnEntryKeepsWhatANewerAppHasAdded() = runBlocking {
		phone.connect().toggle("a")
		phone.profiles.update(FIRST_PROFILE, "Lea", "king")
		phone.sync()
		cloud.put(cloud.text!!.replace("\"name\":\"Lea\"", "\"name\":\"Lea\",\"color\":\"red\"").replaceFirst("{", "{\"createdAt\":5,"))

		phone.profiles.update(FIRST_PROFILE, "Lena", "king")
		phone.sync()

		listOf("\"Lena\"", "\"color\":\"red\"", "\"createdAt\":5").forEach { assertTrue(it, it in cloud.text!!) }
	}

	@Test
	fun aFileThatIsAlmostTooLargeIsNamedUntilItIsSmaller() = runBlocking {
		phone.connect().toggle("a")
		phone.sync()
		val small = cloud.text!!
		// two bytes each
		cloud.put(small.replaceFirst("{", "{\"notes\":\"${"ü".repeat(ALMOST_TOO_LARGE.toInt() / 2)}\","))

		// the second time the server says that nothing has changed
		repeat(2) { assertEquals(SyncProblem.AlmostTooLarge, phone.sync()) }
		cloud.put(small)
		assertNull(phone.sync())
	}

	/** Otherwise it would come back under its real id and nobody could delete it. */
	@Test
	fun entriesWithTheIdOfSomethingElseStayInTheFileButAreNotShown() = runBlocking {
		val example = SyncRepositoryTest::class.java.getResource("/sync/example.json")!!.readText()
		val file = JsonParser.parseString(example).asJsonObject
		val lists = file["profiles"].asJsonObject.entrySet().first().value.asJsonObject
		val otherIds = mapOf(
			SAVED to "ard:other", PROGRESS to "ard:other", FOLLOWED to "ard:other",
			HISTORY to "00000000-0000-4000-8000-0000000000FF", COLLECTIONS to "00000000-0000-4000-8000-0000000000FF",
			OWN_ROWS to "00000000-0000-4000-8000-0000000000FF",
			COLLECTION_SHOWS to "00000000-0000-4000-8000-0000000000CC/ard:other"
		)
		otherIds.forEach { (list, otherId) ->
			val entries = lists[list].asJsonObject
			entries.add(otherId, entries.entrySet().first { it.value.asJsonObject.has("value") }.value.deepCopy())
		}
		cloud.put(file.toString())
		phone.profiles.kidsPin.set("4711")

		repeat(2) { assertNull(phone.connect(onlyHere = setOf(FIRST_PROFILE)).sync()) }

		assertEquals(1, cloud.writeCount)
		val content = phone.content().getValue("Lea")
		otherIds.forEach { (list, otherId) ->
			assertFalse(list, otherId in content.getValue(list))
			assertTrue(list, content.getValue(list).isNotEmpty())
		}
	}

	/** The worker for new episodes reads the list, changes it and stores it, like the sync does. */
	@Test
	fun aSeriesThatArrivesIsNotLostToTheWorker() = runBlocking {
		connectBoth()
		phone.settings.followedSeries.set(listOf(FollowedSeries(series("a"))))
		listOf(phone, television).forEach { it.sync() }
		phone.settings.followedSeries.set(phone.settings.followedSeries.value.value + FollowedSeries(series("b")))
		phone.sync()

		val setting = television.settings.followedSeries
		val hasRead = CountDownLatch(1)
		val worker = thread {
			synchronized(followedSeriesLock) {
				val old = setting.value.value
				hasRead.countDown()
				Thread.sleep(1500)
				setting.set(old.map { it.copy(knownEpisodeIds = listOf("known")) })
			}
		}
		hasRead.await()
		television.sync()
		worker.join()

		assertEquals(listOf("ard:a", "ard:b"), setting.value.value.map { it.item.libraryId })
		assertFalse(television.sync.hasNewChanges())
	}

	@Test
	fun damageOfTheServerIsNamedAndNothingIsLost() = runBlocking {
		phone.connect().toggle("a")
		cloud.hasFolder = true

		mapOf(423 to SyncProblem.Busy, 507 to SyncProblem.Full, 503 to SyncProblem.Server).forEach { (code, problem) ->
			cloud.nextCodes += listOf(null, code)
			assertEquals(problem, phone.sync())
		}
		assertNull(phone.sync())
		assertEquals(listOf("ard:a"), phone.savedIds())
	}

	@Test
	fun theRealPasswordIsNeverStoredReadable() {
		phone.connect()

		assertFalse("app-password" in phone.state.account.value.value.toString())
	}

	@Test
	fun disconnectingCanDeleteTheFileButKeepsWhatIsOnTheDevice() = runBlocking {
		connectBoth()
		phone.toggle("a")
		phone.sync()

		phone.sync.disconnect(deletesFile = false)
		assertTrue(cloud.text != null)
		television.sync()
		television.sync.disconnect(deletesFile = true)

		assertNull(cloud.text)
		assertNull(television.state.account.value.value)
		assertEquals(listOf("ard:a"), television.savedIds())
	}

	/** An entry of every list, checked with the same file on iOS. */
	@Test
	fun theExampleFileIsReadCompletely() = runBlocking {
		val example = SyncRepositoryTest::class.java.getResource("/sync/example.json")!!.readText()
		cloud.put(example)
		phone.profiles.kidsPin.set("4711")

		phone.connect(onlyHere = setOf(FIRST_PROFILE)).sync()

		val expected = readSyncFile(example).profiles.values.associateBy { it.profileEntry!!.value!!.text("name")!! }
		val content = phone.content() - phone.profiles.profiles.value.first().name
		assertEquals(expected.keys, content.keys)
		expected.forEach { (name, lists) ->
			lists.forEach { (list, entries) ->
				assertEquals("$name $list", comparable(toText(entries)), comparable(toText(content.getValue(name)[list]!!)))
			}
		}
	}

	private suspend fun TestDevice.savedMillis(): Long = saved.getSavedTitles().first().single().savedAt.millis

	private fun toText(entries: SyncList) = SyncFile(mapOf("P" to mapOf("list" to entries))).toJson()

	private fun connectBoth() = listOf(phone, television).forEach { it.connect() }

	private fun historyRecord(id: String): HistoryRecord {
		val show = MediathekShow(apiId = "ard:2", title = "2", channel = "ARD", videoUrl = "https://example.org/a.mp4")
		val now = DateTime.now().withMillisOfSecond(0)
		return HistoryRecord(FIRST_PROFILE, HistoryEntry.create(show, now).copy(id = id, share = 0.5, playedSeconds = 60.5))
	}
}

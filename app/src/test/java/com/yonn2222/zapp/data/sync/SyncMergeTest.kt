package com.yonn2222.zapp.data.sync

import com.google.gson.JsonElement
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

/** The examples are the same as in the tests of the iOS app. */
class SyncMergeTest {

	private val merging = syncFixture("merge")
	private val firstTime = syncFixture("first-time")
	private val files = syncFixture("file")

	@Test
	fun everyOrderOfTheDevicesGivesTheExpectedFile() {
		merging["cases"].asJsonArray.map { it.asJsonObject }.forEach { case ->
			val devices = case["devices"].asJsonArray.map(::syncFile)

			ordersOf(devices).forEach { order ->
				assertEquals(case["name"].asString, syncFile(case["expected"]), order.reduce(::merge))
			}
		}
	}

	/** Two devices can have merged the same things before they meet a third one. */
	@Test
	fun itDoesNotMatterWhatWasMergedBefore() {
		merging["cases"].asJsonArray.map { it.asJsonObject }.forEach { case ->
			val devices = case["devices"].asJsonArray.map(::syncFile)
			val (a, b) = devices
			val c = devices.last()

			// what a device writes after it was the only one changes nothing for the others
			assertEquals(case["name"].asString, devices.reduce(::merge), devices.map { merge(it, SyncFile()) }.reduce(::merge))

			assertEquals(case["name"].asString, merge(merge(a, b), c), merge(a, merge(b, c)))
		}
	}

	@Test
	fun mergingTwiceChangesNothing() {
		merging["cases"].asJsonArray.map { it.asJsonObject }.forEach { case ->
			val devices = case["devices"].asJsonArray.map(::syncFile)
			val merged = devices.reduce(::merge)

			devices.forEach { assertEquals(case["name"].asString, merged, merge(merged, it)) }
			assertEquals(merged, readSyncFile(merged.toJson()))
		}
	}

	@Test
	fun profilesWithTheSameNameBelongTogether() {
		firstTime["links"].asJsonArray.map { it.asJsonObject }.forEach { case ->
			var newIds = 0
			val links = linkProfiles(
				profiles = case["profiles"].asJsonArray.map(::localProfile),
				links = texts(case["links"]),
				onlyHere = case["onlyHere"].asJsonArray.map { it.asString }.toSet(),
				deletedHere = case["deletedHere"]?.asJsonArray?.map { it.asString }.orEmpty().toSet(),
				file = syncFile(case["file"]),
				createId = { "new${++newIds}" }
			)

			assertEquals(case["name"].asString, texts(case["expected"]), links)
		}
	}

	@Test
	fun onlyTheUnusedProfileOfANewDeviceMakesRoom() {
		firstTime["choices"].asJsonArray.map { it.asJsonObject }.forEach { case ->
			val choices = profilesToChoose(localProfile(case["openProfile"]), texts(case["links"]), syncFile(case["file"]))

			assertEquals(case["name"].asString, case["expected"].asJsonArray.map { it.asString }, choices)
		}
		firstTime["unused"].asJsonArray.map { it.asJsonObject }.forEach { case ->
			assertEquals(case["name"].asString, case["expected"].asBoolean, localProfile(case["profile"]).isUnused)
		}
		firstTime["empty"].asJsonArray.map { it.asJsonObject }.forEach { case ->
			assertEquals(case["name"].asString, case["expected"].asBoolean, syncProfile(case["profile"]).isEmpty)
		}
	}

	@Test
	fun aNewProfileLosesNothing() {
		firstTime["keepEverything"].asJsonArray.map { it.asJsonObject }.forEach { case ->
			val kept = keepEverything(syncProfile(case["device"]), syncProfile(case["file"]))

			assertEquals(case["name"].asString, syncProfile(case["expected"]), kept)
		}
	}

	@Test
	fun brokenForeignAndNewerFilesAreRefused() {
		files["broken"].asJsonArray.map { it.asString }.forEach { broken ->
			assertThrows(broken, BrokenSyncFileException::class.java) { readSyncFile(broken) }
		}
		files["newer"].asJsonArray.map { it.asString }.forEach { newer ->
			assertThrows(newer, NewerSyncFileException::class.java) { readSyncFile(newer) }
		}
	}

	@Test
	fun whatOnlyANewerAppUnderstandsStays() {
		files["merged"].asJsonArray.map { it.asJsonObject }.forEach { case ->
			val file = readSyncFile(case["file"].toString())
			val merged = merge(file, syncFile(case["device"]).keepingUnknownFields(file))

			assertEquals(case["name"].asString, case["expected"], JsonParser.parseString(merged.toJson()))
			assertEquals(merged, readSyncFile(merged.toJson()))
			assertEquals(case["name"].asString, merged, merge(readSyncFile(merged.toJson()), SyncFile()))
		}
		files["changedFields"].asJsonArray.map { it.asJsonObject }.forEach { case ->
			val (old, understood, device) = listOf("old", "understood", "device").map { case[it].asJsonObject }
			assertEquals(case["name"].asString, case["expected"], changeFields(old, understood, device))
		}
	}

	private fun ordersOf(files: List<SyncFile>): List<List<SyncFile>> {
		if (files.size < 2) return listOf(files)
		return files.indices.flatMap { first ->
			ordersOf(files.filterIndexed { index, _ -> index != first }).map { rest -> listOf(files[first]) + rest }
		}
	}

	private fun localProfile(json: JsonElement) = json.asJsonObject.let {
		LocalProfile(
			it["id"].asString, it["name"].asString, it["isKids"].asBoolean, it["isEmpty"].asBoolean,
			hasLocalData = it["hasLocalData"]?.asBoolean ?: false
		)
	}

	private fun texts(json: JsonElement) = json.asJsonObject.entrySet().associate { it.key to it.value.asString }
}

fun syncFixture(name: String): JsonObject =
	JsonParser.parseString(SyncMergeTest::class.java.getResource("/sync/$name.json")!!.readText()).asJsonObject

/** @param profiles only this part of a file */
fun syncFile(profiles: JsonElement): SyncFile {
	val file = JsonObject()
	file.addProperty("format", SYNC_FORMAT)
	file.addProperty("version", SYNC_VERSION)
	file.add("profiles", profiles)
	return readSyncFile(file.toString())
}

private fun syncProfile(lists: JsonElement): SyncProfile =
	syncFile(JsonObject().apply { add("P", lists) }).profiles.getValue("P")

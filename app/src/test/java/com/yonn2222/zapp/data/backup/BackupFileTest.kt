package com.yonn2222.zapp.data.backup

import com.google.gson.JsonParser
import com.yonn2222.zapp.data.catalog.CatalogItemKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class BackupFileTest {

	private val text = backupText()

	@Test
	fun fileOfTheOtherAppIsReadAndWrittenWithoutALoss() {
		assertEquals(comparable(text), comparable(readBackup(text).withCapitalIds().toJson()))
	}

	@Test
	fun brokenAndForeignFilesAreRefused() {
		val brokenTexts = listOf(
			"",
			"null",
			"[]",
			"kein JSON",
			text.replace("\"position\": 600", "\"position\": NaN"),
			text.dropLast(20),
			text.replace("zapp-backup", "other"),
			text.replace("\"position\": 600", "\"position\": \"x\""),
			text.replace("\"position\": 600", "\"position\": \"600\""),
			text.replace("\"position\": 600", "\"place\": 600"),
			text.replace("\"title\": \"Der Film\"", "\"title\": null"),
			text.replace("\"url_video\"", "\"url\""),
			text.replace("\"createdAt\": \"2026-12-24T20:00:00Z\"", "\"createdAt\": \"gestern\""),
			text.replace("00000000-0000-4000-8000-000000000001", "1"),
			"{\"format\": \"zapp-backup\", \"version\": 1, \"createdAt\": \"2026-12-24T20:00:00Z\", \"device\": {}, \"profiles\": []}"
		)

		brokenTexts.forEach { broken ->
			assertThrows(broken.take(50), BrokenBackupException::class.java) { readBackup(broken) }
		}
	}

	@Test
	fun fileOfANewerAppIsRefusedAlsoIfItsRestIsUnknown() {
		val newerTexts = listOf(
			text.replace("\"version\": 1", "\"version\": 2"),
			"{\"format\": \"zapp-backup\", \"version\": 2, \"unknown\": []}"
		)

		newerTexts.forEach { newer ->
			assertThrows(NewerBackupException::class.java) { readBackup(newer) }
		}
	}

	@Test
	fun entriesWithImpossibleNumbersAreLeftOut() {
		listOf("1e300", "1e999", "-1", "604801").forEach { number ->
			val profile = readBackup(
				text.replace("\"position\": 600", "\"position\": $number")
					.replace("\"playedSeconds\": 590.5", "\"playedSeconds\": $number")
			).profiles[0]

			assertEquals(number, listOf("x1"), profile.progress.map { it.show.apiId })
			assertTrue(number, profile.history.isEmpty())
			assertEquals(number, 3, profile.saved.size)
		}

		val profile = readBackup(
			text.replace("\"durationSeconds\": 5400", "\"durationSeconds\": 1e300")
				.replace("\"share\": 0.125", "\"share\": 1.5")
				.replace("\"minMinutes\": 60", "\"minMinutes\": 1e300")
		).profiles[0]
		assertTrue(profile.ownRows.isEmpty())
		assertEquals(listOf("ard:tatort", "x1"), profile.saved.map { it.title.libraryId })
		assertTrue(profile.history.isEmpty())
	}

	@Test
	fun unknownFieldsAndTitlesOfNewBroadcastersDoNotStopTheRest() {
		val changed = text
			.replace("\"name\": \"Lea\",", "\"name\": \"Lea\", \"futureField\": {\"a\": [1]},")
			.replace("\"source\": \"zdf\"", "\"source\": \"new\"")
			.replace("\"kind\": \"series\",\n                \"source\"", "\"kind\": \"podcast\",\n                \"source\"")

		val profile = readBackup(changed).profiles[0]

		assertEquals(listOf("ard:tatort", "x1"), profile.saved.map { it.title.libraryId })
		assertEquals(CatalogItemKind.Series, profile.saved[0].item!!.kind)
		assertEquals(listOf("x1"), profile.collections!!.single().shows.map { it.title.libraryId })
	}

	@Test
	fun olderFilesHaveNoCollectionsAndNobodyFollowed() {
		val json = JsonParser.parseString(text).asJsonObject
		json["profiles"].asJsonArray.forEach { it.asJsonObject.remove("collections") }

		val profile = readBackup(json.toString()).profiles[0]

		assertNull(profile.collections)
		assertNull(profile.followed)
	}

	/** What the repository does when it writes ids of the database. */
	private fun BackupFile.withCapitalIds() = copy(
		profiles = profiles.map { profile ->
			profile.copy(
				ownRows = profile.ownRows.map { it.copy(id = capitalId(it.id)) },
				history = profile.history.map { it.copy(id = capitalId(it.id)) },
				collections = profile.collections?.map { it.copy(id = capitalId(it.id)) }
			)
		}
	)
}

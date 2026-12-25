package com.yonn2222.zapp.data.library

import android.app.Application
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.test.core.app.ApplicationProvider
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import com.yonn2222.zapp.data.catalog.Broadcaster
import com.yonn2222.zapp.data.catalog.CatalogItem
import com.yonn2222.zapp.data.catalog.CatalogItemKind
import com.yonn2222.zapp.data.collections.CollectionShow
import com.yonn2222.zapp.data.collections.ShowCollection
import com.yonn2222.zapp.data.profiles.ActiveProfile
import com.yonn2222.zapp.data.profiles.FIRST_PROFILE
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.joda.time.DateTime
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class)
class ZappDatabaseMigrationTest {

	private val context = ApplicationProvider.getApplicationContext<Context>()
	private val activeProfile = ActiveProfile(context)
	private val database by lazy { ZappDatabase.create(context) }

	@After
	fun tearDown() = database.close()

	@Test
	fun downloadsBookmarksAndProgressSurviveTheUpdateFromVersion1() = runBlocking {
		createOldDatabase(version = 1) { database ->
			insertShow(database, id = 7, apiId = "abc", bookmarkedAt = 3, position = 5000, downloadStatus = 4)
			database.execSQL(
				"INSERT INTO SavedItem (libraryId, savedAt, id, source, kind, title) " +
					"VALUES ('ard:x', 1, 'x', 'Ard', 'Series', 'Saved')"
			)
		}

		val library = MediathekRepository(database, activeProfile)

		val download = library.getDownloads().first().single()
		assertEquals("content://media/abc", download.downloadedFile)
		assertEquals(DownloadKind.File, download.downloadRecord.downloadKind)
		assertEquals(null, download.downloadQuality)
		assertEquals(listOf(5000L), library.getShowsToContinue().first().map { it.playbackPosition })
		assertEquals(listOf("ard:x", "abc"), savedTitles().map { it.libraryId })
	}

	@Test
	fun everythingOfVersion2BelongsToTheFirstProfile() = runBlocking {
		createOldDatabase(version = 2) { database ->
			insertShow(database, id = 3, apiId = "started", bookmarkedAt = null, position = 5000, downloadStatus = 0)
			insertShow(database, id = 8, apiId = "loaded", bookmarkedAt = 20, position = 60_000, downloadStatus = 4)
			insertShow(database, id = 9, apiId = "newer", bookmarkedAt = 30, position = 0, downloadStatus = 0)
			// is also a saved item
			insertShow(database, id = 10, apiId = "ard:film", bookmarkedAt = 40, position = 0, downloadStatus = 0)
			database.execSQL(
				"UPDATE PersistedMediathekShow SET downloadQuality = 'High', downloadSize = 99, seriesId = 'ard:s', " +
					"episodeNumber = 2 WHERE id = 8"
			)
			database.execSQL(
				"INSERT INTO SavedItem VALUES " +
					"('zdf:s', 1, 's', 'Zdf', 'Series', 'Serie', 'Sub', 'Text', 'ZDF', 'l.jpg', 'p.jpg', NULL, 2, 'd', NULL, NULL, NULL), " +
					"('ard:film', 2, 'film', 'Ard', 'Video', 'Film', NULL, NULL, NULL, NULL, NULL, 60, NULL, NULL, 'ard:s', 'Staffel 1', 3)"
			)
			database.execSQL("INSERT INTO SearchQuery VALUES ('krimi', 1), ('tatort', 2)")
		}

		val library = MediathekRepository(database, activeProfile)
		val loaded = library.getPersistedShow(8).first()
		assertEquals(Quality.High, loaded.downloadQuality)
		assertEquals(99, loaded.downloadSize)
		assertEquals(true, loaded.isFinished)
		assertEquals("ard:s", loaded.mediathekShow.seriesId)
		assertEquals(2, loaded.mediathekShow.episodeNumber)
		assertEquals(listOf("started"), library.getShowsToContinue().first().map { it.mediathekShow.apiId })
		assertEquals("loaded", library.getLastWatchedEpisode("ard:s").first()?.mediathekShow?.apiId)
		assertEquals(listOf("tatort", "krimi"), database.searchDao().getLastQueries(5, FIRST_PROFILE).first())

		val titles = savedTitles()
		assertEquals(listOf("ard:film", "zdf:s", "newer", "loaded"), titles.map { it.libraryId })
		assertEquals(DateTime(20), titles.last().savedAt)
		assertEquals("Title loaded", titles.last().show?.title)
		assertEquals(
			CatalogItem(
				"s", Broadcaster.Zdf, CatalogItemKind.Series, "Serie", "Sub", "Text", "ZDF", "l.jpg", "p.jpg",
				seasonCount = 2, detailsUrl = "d"
			),
			titles[1].item
		)
	}

	@Test
	fun collectionsCanBeUsedAfterTheUpdateFromVersion2() = runBlocking {
		createOldDatabase(version = 2) {}
		val dao = database.collectionDao()
		val show = MediathekShow(apiId = "a", title = "Title", channel = "ARD", videoUrl = "https://a.de/a.mp4")

		dao.add(ShowCollection(FIRST_PROFILE, "c", "Urlaub", DateTime(1)))
		dao.addShow(CollectionShow(FIRST_PROFILE, "c", "a", DateTime(2), 0, item = null, show))

		assertEquals("Urlaub", dao.getCollections(FIRST_PROFILE).first().single().name)
		assertEquals(show, dao.getShows(FIRST_PROFILE).first().single().show)
		assertEquals(setOf("c", "c/a"), database.syncDao().getChanges(FIRST_PROFILE).map { it.entryId }.toSet())
	}

	@Test
	fun newShowsGetIdsThatWereNeverUsedAndOldOnesKeepTheirProgress() = runBlocking {
		createOldDatabase(version = 2) { database ->
			insertShow(database, id = 5, apiId = "old", bookmarkedAt = null, position = 5000, downloadStatus = 0)
		}
		val library = MediathekRepository(database, activeProfile)

		val old = MediathekShow(apiId = "old", title = "New title", channel = "ARD", videoUrl = "https://a.de/b.mp4")
		val updated = library.persistOrUpdateShow(old).first()
		val added = library.persistOrUpdateShow(old.copy(apiId = "added", duration = "60")).first()

		assertEquals(listOf<Any>(5, "New title", 5000L), listOf(updated.id, updated.mediathekShow.title, updated.playbackPosition))
		assertEquals(6, added.id)
		assertEquals(60_000, added.videoDuration)
	}

	private suspend fun savedTitles() = SavedItemRepository(database, activeProfile).getSavedTitles().first()

	private fun insertShow(
		database: SQLiteDatabase,
		id: Int,
		apiId: String,
		bookmarkedAt: Long?,
		position: Long,
		downloadStatus: Int
	) {
		database.execSQL(
			"INSERT INTO PersistedMediathekShow (id, createdAt, downloadId, downloadedAt, downloadedVideoPath, " +
				"downloadStatus, downloadProgress, bookmarked, bookmarkedAt, lastPlayedBackAt, playbackPosition, " +
				"videoDuration, apiId, topic, title, channel, timestamp, size, filmlisteTimestamp, videoUrl) " +
				"VALUES (?, 1, 7, 2, ?, ?, 100, ?, ?, 4, ?, 60000, ?, 'Topic', ?, 'ARD', 0, 0, 0, 'https://a.de/a.mp4')",
			arrayOf<Any?>(
				id, "content://media/$apiId", downloadStatus, if (bookmarkedAt == null) 0 else 1, bookmarkedAt, position,
				apiId, "Title $apiId"
			)
		)
	}

	/** Built from the exported schema, so it is exactly what is installed on devices. */
	private fun createOldDatabase(version: Int, fill: (SQLiteDatabase) -> Unit) {
		val schema = JsonParser
			.parseString(File("schemas/${ZappDatabase::class.java.name}/$version.json").readText())
			.asJsonObject.getAsJsonObject("database")
		val file = context.getDatabasePath("zapp.db").apply { parentFile!!.mkdirs() }

		SQLiteDatabase.openOrCreateDatabase(file, null).use { database ->
			schema.getAsJsonArray("entities").map { it.asJsonObject }.forEach { entity ->
				database.execSQL(entity.createSql(entity))
				entity.getAsJsonArray("indices")?.forEach { database.execSQL(it.asJsonObject.createSql(entity)) }
			}
			schema.getAsJsonArray("setupQueries").forEach { database.execSQL(it.asString) }
			fill(database)
			database.version = version
		}
	}

	private fun JsonObject.createSql(entity: JsonObject): String {
		return get("createSql").asString.replace("\${TABLE_NAME}", entity.get("tableName").asString)
	}
}

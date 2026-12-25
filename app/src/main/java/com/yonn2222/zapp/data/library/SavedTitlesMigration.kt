package com.yonn2222.zapp.data.library

import android.database.Cursor
import androidx.sqlite.db.SupportSQLiteDatabase
import com.yonn2222.zapp.data.catalog.Broadcaster
import com.yonn2222.zapp.data.catalog.CatalogItem
import com.yonn2222.zapp.data.catalog.CatalogItemKind
import com.yonn2222.zapp.data.profiles.FIRST_PROFILE

/** The items of the catalog and the bookmarks of the classic search become one list, in this order. */
fun uniteSavedTitles(db: SupportSQLiteDatabase) {
	db.execSQL(
		"CREATE TABLE `SavedTitle` (`profileId` TEXT NOT NULL, `libraryId` TEXT NOT NULL, " +
			"`savedAt` INTEGER NOT NULL, `position` INTEGER NOT NULL, `item` TEXT, `show` TEXT, " +
			"PRIMARY KEY(`profileId`, `libraryId`))"
	)

	db.query("SELECT * FROM `SavedItem` ORDER BY `savedAt` DESC").use { cursor ->
		while (cursor.moveToNext()) {
			val item = readItem(cursor)
			insertAtTheEnd(db, item.libraryId, cursor.number("savedAt"), item, show = null)
		}
	}
	db.query("SELECT * FROM `PersistedMediathekShow` WHERE `bookmarked` ORDER BY `bookmarkedAt` DESC").use { cursor ->
		while (cursor.moveToNext()) {
			val show = readShow(cursor)
			val item = show.toCatalogItem()
			val savedAt = cursor.number("bookmarkedAt")?.takeIf { it > 0 } ?: cursor.number("createdAt")
			insertAtTheEnd(db, show.apiId, savedAt, item, show.takeIf { item == null })
		}
	}

	db.execSQL("DROP TABLE `SavedItem`")
}

private fun insertAtTheEnd(
	db: SupportSQLiteDatabase,
	libraryId: String,
	savedAt: Long?,
	item: CatalogItem?,
	show: MediathekShow?
) {
	db.execSQL(
		// a video can be in both old lists
		"INSERT OR IGNORE INTO `SavedTitle` SELECT ?, ?, ?, COALESCE(MIN(`position`), 1) - 1, ?, ? FROM `SavedTitle`",
		arrayOf<Any?>(FIRST_PROFILE, libraryId, savedAt, JsonConverters.fromItem(item), JsonConverters.fromShow(show))
	)
}

private fun readItem(cursor: Cursor) = CatalogItem(
	id = cursor.text("id")!!,
	source = Broadcaster.valueOf(cursor.text("source")!!),
	kind = CatalogItemKind.valueOf(cursor.text("kind")!!),
	title = cursor.text("title")!!,
	subtitle = cursor.text("subtitle"),
	description = cursor.text("description"),
	channel = cursor.text("channel"),
	landscapeImageUrl = cursor.text("landscapeImageUrl"),
	portraitImageUrl = cursor.text("portraitImageUrl"),
	durationSeconds = cursor.number("durationSeconds")?.toInt(),
	seasonCount = cursor.number("seasonCount")?.toInt(),
	detailsUrl = cursor.text("detailsUrl"),
	seriesId = cursor.text("seriesId"),
	seasonTitle = cursor.text("seasonTitle"),
	episodeNumber = cursor.number("episodeNumber")?.toInt()
)

private fun readShow(cursor: Cursor) = MediathekShow(
	apiId = cursor.text("apiId")!!,
	topic = cursor.text("topic")!!,
	title = cursor.text("title")!!,
	description = cursor.text("description"),
	channel = cursor.text("channel")!!,
	timestamp = cursor.number("timestamp")!!.toInt(),
	size = cursor.number("size")!!,
	duration = cursor.text("duration"),
	filmlisteTimestamp = cursor.number("filmlisteTimestamp")!!.toInt(),
	websiteUrl = cursor.text("websiteUrl"),
	subtitleUrl = cursor.text("subtitleUrl"),
	videoUrl = cursor.text("videoUrl")!!,
	videoUrlLow = cursor.text("videoUrlLow"),
	videoUrlHd = cursor.text("videoUrlHd"),
	imageUrl = cursor.text("imageUrl"),
	hlsUrl = cursor.text("hlsUrl"),
	detailsUrl = cursor.text("detailsUrl"),
	seriesId = cursor.text("seriesId"),
	seasonTitle = cursor.text("seasonTitle"),
	episodeNumber = cursor.number("episodeNumber")?.toInt()
)

private fun Cursor.text(column: String): String? {
	val index = getColumnIndexOrThrow(column)
	return if (isNull(index)) null else getString(index)
}

private fun Cursor.number(column: String): Long? {
	val index = getColumnIndexOrThrow(column)
	return if (isNull(index)) null else getLong(index)
}

package com.yonn2222.zapp.data.library

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.yonn2222.zapp.data.profiles.FIRST_PROFILE

private const val SHOW_COLUMNS = "`id`, `createdAt`, `showUpdatedAt`, `downloadId`, `downloadedAt`, " +
	"`downloadedVideoPath`, `downloadStatus`, `downloadProgress`, `downloadKind`, `downloadQuality`, `downloadSize`, " +
	"`apiId`, `topic`, `title`, `description`, `channel`, `timestamp`, `size`, `duration`, `filmlisteTimestamp`, " +
	"`websiteUrl`, `subtitleUrl`, `videoUrl`, `videoUrlLow`, `videoUrlHd`, `imageUrl`, `hlsUrl`, `detailsUrl`, " +
	"`seriesId`, `seasonTitle`, `episodeNumber`"

/**
 * Everything the user has done gets a profile. What is already there goes to the first one.
 *
 * Old Android versions can not remove columns or change keys, so the tables are built again.
 */
object ProfilesMigration : Migration(2, 3) {

	override fun migrate(db: SupportSQLiteDatabase) {
		uniteSavedTitles(db)
		moveProgress(db)
		rebuildShows(db)
		rebuildSearches(db)
		createHistory(db)
		createCollections(db)
		createSyncChanges(db)
	}

	private fun moveProgress(db: SupportSQLiteDatabase) {
		db.execSQL(
			"CREATE TABLE `ProfileShow` (`profileId` TEXT NOT NULL, `showId` INTEGER NOT NULL, " +
				"`lastPlayedBackAt` INTEGER, `playbackPosition` INTEGER NOT NULL, `videoDuration` INTEGER NOT NULL, " +
				"`hasDownload` INTEGER NOT NULL, PRIMARY KEY(`profileId`, `showId`))"
		)
		db.execSQL("CREATE INDEX `index_ProfileShow_showId` ON `ProfileShow` (`showId`)")
		db.execSQL(
			"INSERT INTO `ProfileShow` SELECT '$FIRST_PROFILE', `id`, `lastPlayedBackAt`, `playbackPosition`, " +
				"`videoDuration`, `downloadStatus` != 0 FROM `PersistedMediathekShow`"
		)
	}

	private fun rebuildShows(db: SupportSQLiteDatabase) {
		db.execSQL("ALTER TABLE `PersistedMediathekShow` RENAME TO `OldShow`")
		db.execSQL("DROP INDEX `index_PersistedMediathekShow_apiId`")
		db.execSQL(
			"CREATE TABLE `PersistedMediathekShow` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
				"`createdAt` INTEGER NOT NULL, `showUpdatedAt` INTEGER, `downloadId` INTEGER NOT NULL, " +
				"`downloadedAt` INTEGER, `downloadedVideoPath` TEXT, `downloadStatus` INTEGER NOT NULL, " +
				"`downloadProgress` INTEGER NOT NULL, `downloadKind` TEXT NOT NULL, `downloadQuality` TEXT, " +
				"`downloadSize` INTEGER NOT NULL, `downloadError` TEXT, `apiId` TEXT NOT NULL, `topic` TEXT NOT NULL, " +
				"`title` TEXT NOT NULL, `description` TEXT, `channel` TEXT NOT NULL, `timestamp` INTEGER NOT NULL, " +
				"`size` INTEGER NOT NULL, `duration` TEXT, `filmlisteTimestamp` INTEGER NOT NULL, " +
				"`websiteUrl` TEXT, `subtitleUrl` TEXT, `videoUrl` TEXT NOT NULL, `videoUrlLow` TEXT, " +
				"`videoUrlHd` TEXT, `imageUrl` TEXT, `hlsUrl` TEXT, `detailsUrl` TEXT, `seriesId` TEXT, " +
				"`seasonTitle` TEXT, `episodeNumber` INTEGER, `genre` TEXT, `availableUntil` INTEGER, `minimumAge` INTEGER)"
		)
		db.execSQL("INSERT INTO `PersistedMediathekShow` ($SHOW_COLUMNS) SELECT $SHOW_COLUMNS FROM `OldShow`")
		db.execSQL("DROP TABLE `OldShow`")
		db.execSQL("CREATE UNIQUE INDEX `index_PersistedMediathekShow_apiId` ON `PersistedMediathekShow` (`apiId`)")
	}

	private fun rebuildSearches(db: SupportSQLiteDatabase) {
		db.execSQL("ALTER TABLE `SearchQuery` RENAME TO `OldSearchQuery`")
		db.execSQL(
			"CREATE TABLE `SearchQuery` (`profileId` TEXT NOT NULL, `query` TEXT NOT NULL, `date` INTEGER NOT NULL, " +
				"PRIMARY KEY(`profileId`, `query`))"
		)
		db.execSQL("INSERT INTO `SearchQuery` SELECT '$FIRST_PROFILE', `query`, `date` FROM `OldSearchQuery`")
		db.execSQL("DROP TABLE `OldSearchQuery`")
	}

	private fun createHistory(db: SupportSQLiteDatabase) {
		db.execSQL(
			"CREATE TABLE `History` (`profileId` TEXT NOT NULL, `id` TEXT NOT NULL, `showId` TEXT NOT NULL, " +
				"`title` TEXT NOT NULL, `channel` TEXT NOT NULL, `seriesId` TEXT, `seriesTitle` TEXT, `genre` TEXT, " +
				"`imageUrl` TEXT, `detailsUrl` TEXT, `videoUrl` TEXT, `start` INTEGER NOT NULL, " +
				"`end` INTEGER NOT NULL, `playedSeconds` REAL NOT NULL, `length` REAL NOT NULL, " +
				"`share` REAL NOT NULL, PRIMARY KEY(`profileId`, `id`))"
		)
	}

	private fun createCollections(db: SupportSQLiteDatabase) {
		db.execSQL(
			"CREATE TABLE `ShowCollection` (`profileId` TEXT NOT NULL, `id` TEXT NOT NULL, `name` TEXT NOT NULL, " +
				"`createdAt` INTEGER NOT NULL, `sortOrder` TEXT NOT NULL, PRIMARY KEY(`profileId`, `id`))"
		)
		db.execSQL(
			"CREATE TABLE `CollectionShow` (`profileId` TEXT NOT NULL, `collectionId` TEXT NOT NULL, " +
				"`libraryId` TEXT NOT NULL, `addedAt` INTEGER NOT NULL, `position` INTEGER NOT NULL, `item` TEXT, `show` TEXT, " +
				"PRIMARY KEY(`profileId`, `collectionId`, `libraryId`))"
		)
	}

	private fun createSyncChanges(db: SupportSQLiteDatabase) {
		db.execSQL(
			"CREATE TABLE `SyncChange` (`profileId` TEXT NOT NULL, `list` TEXT NOT NULL, `entryId` TEXT NOT NULL, " +
				"`changedAt` INTEGER NOT NULL, `changedBy` TEXT, `isDeleted` INTEGER NOT NULL, " +
				"PRIMARY KEY(`profileId`, `list`, `entryId`))"
		)
	}
}

package com.yonn2222.zapp.data.library

import android.content.Context
import androidx.room.AutoMigration
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import com.yonn2222.zapp.data.backup.BackupDao
import com.yonn2222.zapp.data.collections.CollectionDao
import com.yonn2222.zapp.data.collections.CollectionShow
import com.yonn2222.zapp.data.collections.ShowCollection
import com.yonn2222.zapp.data.history.HistoryDao
import com.yonn2222.zapp.data.history.HistoryRecord
import com.yonn2222.zapp.data.profiles.ProfileDao
import com.yonn2222.zapp.data.search.SearchDao
import com.yonn2222.zapp.data.search.SearchQuery
import com.yonn2222.zapp.data.sync.SyncChange
import com.yonn2222.zapp.data.sync.SyncDao
import com.yonn2222.zapp.data.sync.SyncTriggers

/** Every table except [StoredShow] has a column "profileId", which is part of its key. */
@Database(
	entities = [
		StoredShow::class, ProfileShow::class, SavedTitle::class, SearchQuery::class, HistoryRecord::class,
		ShowCollection::class, CollectionShow::class, SyncChange::class
	],
	version = 3,
	exportSchema = true,
	autoMigrations = [AutoMigration(from = 1, to = 2)]
)
@TypeConverters(DownloadStatusConverter::class, DateTimeConverter::class, JsonConverters::class)
abstract class ZappDatabase : RoomDatabase() {

	companion object {

		fun create(applicationContext: Context): ZappDatabase {
			return Room
				.databaseBuilder(applicationContext, ZappDatabase::class.java, "zapp.db")
				.addMigrations(ProfilesMigration)
				.addCallback(SyncTriggers)
				.build()
		}

	}

	abstract fun mediathekShowDao(): MediathekShowDao

	abstract fun savedTitleDao(): SavedTitleDao

	abstract fun searchDao(): SearchDao

	abstract fun historyDao(): HistoryDao

	abstract fun collectionDao(): CollectionDao

	abstract fun profileDao(): ProfileDao

	abstract fun backupDao(): BackupDao

	abstract fun syncDao(): SyncDao

}

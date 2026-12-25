package com.yonn2222.zapp.data.sync

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query

@Dao
interface SyncDao {

	@Query("SELECT * FROM SyncChange WHERE profileId = :profileId")
	suspend fun getChanges(profileId: String): List<SyncChange>

	@Insert(onConflict = OnConflictStrategy.REPLACE)
	suspend fun save(changes: List<SyncChange>)

	@Query("DELETE FROM SyncChange WHERE profileId = :profileId AND isDeleted")
	suspend fun forgetDeletions(profileId: String)

	/** @return true if the profile has something that is not synced */
	@Query(
		"SELECT EXISTS (SELECT * FROM ProfileShow WHERE profileId = :profileId AND hasDownload) " +
			"OR EXISTS (SELECT * FROM SearchQuery WHERE profileId = :profileId)"
	)
	suspend fun hasLocalData(profileId: String): Boolean

	/** @return true if something has changed that is not in the synced file yet */
	@Query("SELECT EXISTS (SELECT * FROM SyncChange WHERE profileId IN (:profileIds) AND changedBy IS NULL)")
	suspend fun hasNewChanges(profileIds: Collection<String>): Boolean

	/**
	 * The same order on every device: by the time, not by when the titles have arrived here. The synced
	 * file only has whole seconds.
	 */
	@Query(
		"UPDATE SavedTitle SET position = (SELECT COUNT(*) FROM SavedTitle AS other " +
			"WHERE other.profileId = SavedTitle.profileId AND (other.savedAt / 1000 < SavedTitle.savedAt / 1000 " +
			"OR (other.savedAt / 1000 = SavedTitle.savedAt / 1000 AND other.libraryId <= SavedTitle.libraryId))) " +
			"WHERE profileId = :profileId"
	)
	suspend fun sortSavedTitles(profileId: String)
}

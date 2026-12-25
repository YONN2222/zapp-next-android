package com.yonn2222.zapp.data.library

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface SavedTitleDao {

	@Query("SELECT * FROM SavedTitle WHERE profileId = :profileId ORDER BY position DESC")
	fun getAll(profileId: String): Flow<List<SavedTitle>>

	/** Profiles that have saved or started something. */
	@Query(
		"SELECT profileId FROM SavedTitle UNION SELECT profileId FROM CollectionShow " +
			"UNION SELECT profileId FROM ProfileShow WHERE playbackPosition > 0"
	)
	suspend fun getProfileIds(): List<String>

	@Insert(onConflict = OnConflictStrategy.IGNORE)
	suspend fun add(titles: List<SavedTitle>)

	/** @return 0 if it was not on the list */
	@Query("DELETE FROM SavedTitle WHERE profileId = :profileId AND libraryId = :libraryId")
	suspend fun delete(libraryId: String, profileId: String): Int

	@Query("SELECT COALESCE(MAX(position), 0) FROM SavedTitle WHERE profileId = :profileId")
	suspend fun getFirstPosition(profileId: String): Int
}

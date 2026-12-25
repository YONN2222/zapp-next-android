package com.yonn2222.zapp.data.history

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface HistoryDao {

	/** The last one first. */
	@Query("SELECT * FROM History WHERE profileId = :profileId ORDER BY start DESC")
	fun getAll(profileId: String): Flow<List<HistoryRecord>>

	@Query("SELECT * FROM History WHERE profileId = :profileId ORDER BY start DESC LIMIT 1")
	suspend fun getLast(profileId: String): HistoryRecord?

	/** Known ones stay as they are. */
	@Insert(onConflict = OnConflictStrategy.IGNORE)
	suspend fun add(records: List<HistoryRecord>)

	/** @return 0 if it was removed in the meantime */
	@Update
	suspend fun update(record: HistoryRecord): Int

	@Query("DELETE FROM History WHERE profileId = :profileId AND id = :id")
	suspend fun delete(id: String, profileId: String)

	@Query("DELETE FROM History WHERE profileId = :profileId")
	suspend fun deleteAll(profileId: String)
}

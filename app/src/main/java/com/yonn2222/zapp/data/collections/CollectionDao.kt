package com.yonn2222.zapp.data.collections

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

@Dao
interface CollectionDao {

	@Query("SELECT * FROM ShowCollection WHERE profileId = :profileId ORDER BY createdAt, rowid")
	fun getCollections(profileId: String): Flow<List<ShowCollection>>

	/** Of all collections of the profile, in the order sorted by hand. */
	@Query("SELECT * FROM CollectionShow WHERE profileId = :profileId ORDER BY position, libraryId")
	fun getShows(profileId: String): Flow<List<CollectionShow>>

	@Query("SELECT COUNT(*) FROM ShowCollection WHERE profileId = :profileId")
	suspend fun count(profileId: String): Int

	@Insert
	suspend fun add(collection: ShowCollection)

	@Query("UPDATE ShowCollection SET name = :name WHERE profileId = :profileId AND id = :id")
	suspend fun rename(id: String, name: String, profileId: String)

	@Query("UPDATE ShowCollection SET sortOrder = :sortOrder WHERE profileId = :profileId AND id = :id")
	suspend fun setSortOrder(id: String, sortOrder: CollectionOrder, profileId: String)

	@Transaction
	suspend fun delete(id: String, profileId: String) {
		deleteCollection(id, profileId)
		deleteShows(id, profileId)
	}

	@Query("DELETE FROM ShowCollection WHERE profileId = :profileId AND id = :id")
	suspend fun deleteCollection(id: String, profileId: String)

	@Query("DELETE FROM CollectionShow WHERE profileId = :profileId AND collectionId = :collectionId")
	suspend fun deleteShows(collectionId: String, profileId: String)

	@Insert(onConflict = OnConflictStrategy.IGNORE)
	suspend fun addShow(show: CollectionShow)

	/** @return 0 if it was not in the collection */
	@Query(
		"DELETE FROM CollectionShow " +
			"WHERE profileId = :profileId AND collectionId = :collectionId AND libraryId = :libraryId"
	)
	suspend fun removeShow(collectionId: String, libraryId: String, profileId: String): Int

	@Query(
		"SELECT COALESCE(MIN(position), 0) FROM CollectionShow " +
			"WHERE profileId = :profileId AND collectionId = :collectionId"
	)
	suspend fun getFirstPosition(collectionId: String, profileId: String): Int

	@Query(
		"SELECT libraryId FROM CollectionShow " +
			"WHERE profileId = :profileId AND collectionId = :collectionId ORDER BY position, libraryId"
	)
	suspend fun getShowIds(collectionId: String, profileId: String): List<String>

	@Query(
		"UPDATE CollectionShow SET position = :position " +
			"WHERE profileId = :profileId AND collectionId = :collectionId AND libraryId = :libraryId"
	)
	suspend fun setPosition(collectionId: String, libraryId: String, position: Int, profileId: String)

	@Transaction
	suspend fun setOrder(collectionId: String, libraryIds: List<String>, profileId: String) {
		libraryIds.forEachIndexed { index, libraryId -> setPosition(collectionId, libraryId, index, profileId) }
	}
}

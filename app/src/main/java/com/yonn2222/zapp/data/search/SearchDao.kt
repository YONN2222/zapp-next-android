package com.yonn2222.zapp.data.search

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface SearchDao {

	@Query("SELECT `query` FROM SearchQuery WHERE profileId = :profileId ORDER BY date DESC LIMIT :limit")
	fun getLastQueries(limit: Int, profileId: String): Flow<List<String>>

	@Query("DELETE FROM SearchQuery WHERE profileId = :profileId AND `query` = :query")
	suspend fun deleteQuery(query: String, profileId: String)

	@Query("DELETE FROM SearchQuery WHERE profileId = :profileId")
	suspend fun deleteAllQueries(profileId: String)

	@Upsert
	suspend fun saveQuery(query: SearchQuery)

}

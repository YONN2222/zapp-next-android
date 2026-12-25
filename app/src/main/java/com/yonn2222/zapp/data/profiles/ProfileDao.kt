package com.yonn2222.zapp.data.profiles

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Transaction

@Dao
interface ProfileDao {

	/** Every table with a column "profileId" has to be here. */
	@Transaction
	suspend fun deleteProfile(profileId: String) {
		deleteSavedTitles(profileId)
		deleteSearches(profileId)
		deleteHistory(profileId)
		deleteCollections(profileId)
		deleteCollectionShows(profileId)
		deleteProgress(profileId)
		deleteUnusedShows()
		// at the end, because every deletion above is noted there
		deleteSyncChanges(profileId)
	}

	@Query("DELETE FROM SavedTitle WHERE profileId = :profileId")
	suspend fun deleteSavedTitles(profileId: String)

	@Query("DELETE FROM SearchQuery WHERE profileId = :profileId")
	suspend fun deleteSearches(profileId: String)

	@Query("DELETE FROM History WHERE profileId = :profileId")
	suspend fun deleteHistory(profileId: String)

	@Query("DELETE FROM ShowCollection WHERE profileId = :profileId")
	suspend fun deleteCollections(profileId: String)

	@Query("DELETE FROM CollectionShow WHERE profileId = :profileId")
	suspend fun deleteCollectionShows(profileId: String)

	@Query("DELETE FROM ProfileShow WHERE profileId = :profileId")
	suspend fun deleteProgress(profileId: String)

	@Query("DELETE FROM SyncChange WHERE profileId = :profileId")
	suspend fun deleteSyncChanges(profileId: String)

	/** Shows that nobody has watched or downloaded any more. */
	@Query("DELETE FROM PersistedMediathekShow WHERE downloadStatus = 0 AND id NOT IN (SELECT showId FROM ProfileShow)")
	suspend fun deleteUnusedShows()
}

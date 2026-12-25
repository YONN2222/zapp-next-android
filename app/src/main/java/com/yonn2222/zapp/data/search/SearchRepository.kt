package com.yonn2222.zapp.data.search

import com.yonn2222.zapp.data.library.ZappDatabase
import com.yonn2222.zapp.data.profiles.ActiveProfile
import com.yonn2222.zapp.data.settings.AppSettings
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flatMapLatest
import org.joda.time.DateTime

/** Recent searches of the active profile. */
class SearchRepository(
	database: ZappDatabase,
	private val settings: AppSettings,
	private val activeProfile: ActiveProfile
) {

	private val dao = database.searchDao()

	private val profileId: String
		get() = activeProfile.id.value

	@OptIn(ExperimentalCoroutinesApi::class)
	fun getLastQueries(limit: Int): Flow<List<String>> {
		return activeProfile.id.flatMapLatest { dao.getLastQueries(limit, it) }
	}

	/** Does nothing if the user does not want searches to be remembered. */
	suspend fun saveQuery(query: String) {
		if (query.isNotBlank() && settings.remembersSearches.value.value) {
			dao.saveQuery(SearchQuery(profileId, query.trim(), DateTime.now()))
		}
	}

	suspend fun deleteQuery(query: String) = dao.deleteQuery(query, profileId)

	suspend fun deleteAllQueries() = dao.deleteAllQueries(profileId)
}

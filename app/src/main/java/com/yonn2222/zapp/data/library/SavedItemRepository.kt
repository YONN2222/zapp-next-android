package com.yonn2222.zapp.data.library

import com.yonn2222.zapp.data.catalog.CatalogItem
import com.yonn2222.zapp.data.profiles.ActiveProfile
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import org.joda.time.DateTime

/** The list of the active profile, last added first. */
class SavedItemRepository(private val database: ZappDatabase, private val activeProfile: ActiveProfile) {

	private val dao = database.savedTitleDao()

	@OptIn(ExperimentalCoroutinesApi::class)
	fun getSavedTitles(): Flow<List<SavedTitle>> = activeProfile.id.flatMapLatest { dao.getAll(it) }

	/** Without the videos of the classic search. */
	fun getSavedItems(): Flow<List<CatalogItem>> = getSavedTitles().map { titles -> titles.mapNotNull { it.item } }

	/** Adds the item to the list or removes it if it is already there. */
	suspend fun toggle(item: CatalogItem) = toggle(KeptTitle.of(item))

	suspend fun toggle(show: MediathekShow) = toggle(KeptTitle.of(show))

	/** Also removes its copies, see [withoutCopies]. */
	suspend fun remove(libraryId: String) {
		val titles = getSavedTitles().first()
		val videoId = titles.find { it.libraryId == libraryId }?.videoId

		titles.filter { it.videoId == videoId }.forEach { dao.delete(it.libraryId, it.profileId) }
	}

	suspend fun removeAll() = database.profileDao().deleteSavedTitles(activeProfile.id.value)

	private suspend fun toggle(title: KeptTitle) {
		val profileId = activeProfile.id.value

		if (dao.delete(title.libraryId, profileId) == 0) {
			val position = dao.getFirstPosition(profileId) + 1
			dao.add(listOf(SavedTitle(profileId, title.libraryId, DateTime.now(), position, title.item, title.show)))
		}
	}
}

package com.yonn2222.zapp.data.collections

import com.yonn2222.zapp.data.library.KeptTitle
import com.yonn2222.zapp.data.library.ZappDatabase
import com.yonn2222.zapp.data.profiles.ActiveProfile
import com.yonn2222.zapp.data.search.OwnRowRepository
import java.util.UUID
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import org.joda.time.DateTime

const val MAX_COLLECTIONS = 50

/** The collections of the active profile, the oldest one first. */
class CollectionRepository(
	database: ZappDatabase,
	private val activeProfile: ActiveProfile,
	/** A collection can be a row of home, which has to follow its name. */
	private val ownRows: OwnRowRepository
) {

	private val dao = database.collectionDao()

	private val profileId: String
		get() = activeProfile.id.value

	@OptIn(ExperimentalCoroutinesApi::class)
	fun getCollections(): Flow<List<OwnCollection>> = activeProfile.id.flatMapLatest { profileId ->
		combine(dao.getCollections(profileId), dao.getShows(profileId)) { collections, shows ->
			val showsOf = shows.groupBy { it.collectionId }
			collections.map { OwnCollection(it.id, it.name, it.sortOrder, showsOf[it.id].orEmpty()) }
		}
	}

	/** @return the id, or null without a name or if there are already too many */
	suspend fun create(name: String): String? {
		if (name.isBlank() || dao.count(profileId) >= MAX_COLLECTIONS) {
			return null
		}

		val id = UUID.randomUUID().toString()
		dao.add(ShowCollection(profileId, id, name.trim(), DateTime.now()))
		return id
	}

	suspend fun rename(id: String, name: String) {
		if (name.isBlank()) {
			return
		}

		dao.rename(id, name.trim(), profileId)
		ownRows.rowOfCollection(id)?.let { ownRows.rename(it.key, name) }
	}

	/** The shows stay in the other collections. */
	suspend fun delete(id: String) {
		ownRows.rowOfCollection(id)?.let { ownRows.delete(it.key) }
		dao.delete(id, profileId)
	}

	suspend fun sort(id: String, order: CollectionOrder) = dao.setSortOrder(id, order, profileId)

	/** Adds the show or removes it if it is already in there. */
	suspend fun toggle(title: KeptTitle, collectionId: String) {
		val profileId = profileId

		if (dao.removeShow(collectionId, title.libraryId, profileId) == 0) {
			val position = dao.getFirstPosition(collectionId, profileId) - 1
			dao.addShow(
				CollectionShow(
					profileId, collectionId, title.libraryId, DateTime.now(), position, title.item, title.show
				)
			)
		}
	}

	/** Moves a show in the order sorted by hand, with -1 one place to the front. */
	suspend fun move(libraryId: String, collectionId: String, step: Int) {
		val profileId = profileId
		val ids = dao.getShowIds(collectionId, profileId).toMutableList()
		val from = ids.indexOf(libraryId)
		val to = from + step

		if (from < 0 || to !in ids.indices) {
			return
		}

		ids.add(to, ids.removeAt(from))
		dao.setOrder(collectionId, ids, profileId)
	}
}

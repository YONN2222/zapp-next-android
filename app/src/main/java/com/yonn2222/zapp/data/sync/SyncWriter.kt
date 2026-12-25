package com.yonn2222.zapp.data.sync

import androidx.room.withTransaction
import com.google.gson.JsonObject
import com.yonn2222.zapp.data.backup.readCollection
import com.yonn2222.zapp.data.backup.readHistoryEntry
import com.yonn2222.zapp.data.backup.readItem
import com.yonn2222.zapp.data.backup.readProgress
import com.yonn2222.zapp.data.backup.readRow
import com.yonn2222.zapp.data.backup.readTitle
import com.yonn2222.zapp.data.backup.storeProgress
import com.yonn2222.zapp.data.backup.toOwnRow
import com.yonn2222.zapp.data.catalog.Broadcaster
import com.yonn2222.zapp.data.collections.CollectionOrder
import com.yonn2222.zapp.data.collections.CollectionShow
import com.yonn2222.zapp.data.collections.ShowCollection
import com.yonn2222.zapp.data.follow.FollowedSeries
import com.yonn2222.zapp.data.follow.followedSeriesLock
import com.yonn2222.zapp.data.history.HistoryRecord
import com.yonn2222.zapp.data.library.SavedTitle
import com.yonn2222.zapp.data.library.ZappDatabase
import com.yonn2222.zapp.data.settings.AppSettings
import com.yonn2222.zapp.data.settings.Setting

private const val LONGEST_VALUE = 100_000

/** The collections have to be there before their shows. */
private val databaseLists = listOf(SAVED, PROGRESS, HISTORY, COLLECTIONS, COLLECTION_SHOWS)

/**
 * Brings the merged entries of a profile onto this device. Leaves out what this version can not read or what
 * has the id of something else, it stays in the file. And what the user has changed since the snapshot, which
 * comes with the next sync.
 */
class SyncWriter(private val database: ZappDatabase, private val settings: AppSettings) {

	private val dao = database.syncDao()

	/** What to write for one profile. */
	private class Target(
		val profileId: String,
		val isKids: Boolean,
		val snapshot: ProfileSnapshot,
		val inFile: SyncProfile,
		val readsAll: Boolean
	) {
		fun isNew(list: String, fileId: String, entry: SyncEntry): Boolean =
			readsAll || !entry.isSameChange(snapshot.lists[list]?.get(fileId))

		/** A row of the database that is too large can be written, but never read again. */
		fun isAllowed(list: String, value: JsonObject?): Boolean = value == null ||
			(!(isKids && isFromClassicSearch(list, value)) && value.toString().length <= LONGEST_VALUE)
	}

	/**
	 * Use it on the main thread, like all settings.
	 *
	 * @param readsAll also what has not changed
	 */
	suspend fun write(profileId: String, isKids: Boolean, snapshot: ProfileSnapshot, inFile: SyncProfile, readsAll: Boolean) {
		val target = Target(profileId, isKids, snapshot, inFile, readsAll)

		database.withTransaction {
			val changesNow = dao.getChangesByList(profileId)
			databaseLists.forEach { list -> writeList(target, list, changesNow[list].orEmpty()) }
		}

		val settings = settings.of(profileId)
		// the worker for new episodes changes the same list
		synchronized(followedSeriesLock) {
			writeSetting(target, FOLLOWED, settings.followedSeries, settings.followedSeriesChanges, { it.item.libraryId }) { json, old ->
				readItem(json["item"])?.let { FollowedSeries(it, old?.knownEpisodeIds) }
			}
		}
		writeSetting(target, OWN_ROWS, settings.ownRows, settings.ownRowsChanges, { it.key }) { json, _ ->
			readRow(json)?.toOwnRow()
		}
	}

	/** What was deleted before a profile is synced for the first time is nobody else's business. */
	suspend fun forgetDeletions(profileId: String) {
		dao.forgetDeletions(profileId)
		val settings = settings.of(profileId)
		listOf(settings.followedSeriesChanges, settings.ownRowsChanges).forEach { changes ->
			changes.set(changes.value.value.filterValues { !it.isDeleted })
		}
	}

	private suspend fun writeList(target: Target, list: String, changesNow: Map<String, EntryChange>) {
		val profileId = target.profileId
		val changesBefore = target.snapshot.changes[list].orEmpty()
		var isAnythingNew = false

		val written = target.inFile[list].orEmpty().filter { (fileId, entry) ->
			val id = toLocalId(list, fileId)
			val isNew = target.isNew(list, fileId, entry)
			val isWritten = changesNow[id] == changesBefore[id] &&
				(!isNew || (target.isAllowed(list, entry.value) && writeEntry(profileId, list, id, entry.value, target.inFile)))
			isAnythingNew = isAnythingNew || (isNew && isWritten)
			isWritten
		}

		// the triggers have noted the time of now for all of this
		dao.save(
			written.map { (fileId, entry) -> SyncChange(profileId, list, toLocalId(list, fileId), entry.toChange()) }
				.filter { it.change != changesBefore[it.entryId] || isAnythingNew }
		)
		if (list == SAVED && isAnythingNew) {
			dao.sortSavedTitles(profileId)
		}
	}

	/** @param value null deletes it. @return false if this version can not read it */
	private suspend fun writeEntry(
		profileId: String,
		list: String,
		id: String,
		value: JsonObject?,
		inFile: SyncProfile
	): Boolean = when (list) {
		SAVED -> writeSavedTitle(profileId, id, value)
		PROGRESS -> writeProgress(profileId, id, value)
		HISTORY -> writeHistoryEntry(profileId, id, value)
		COLLECTIONS -> writeCollection(profileId, id, value)
		else -> {
			val collection = inFile[COLLECTIONS]?.get(toFileId(COLLECTIONS, id.substringBefore('/')))
			// another device can have deleted the collection
			(value == null || collection?.value != null) && writeCollectionShow(profileId, id, value)
		}
	}

	private suspend fun writeSavedTitle(profileId: String, id: String, value: JsonObject?): Boolean {
		val title = value?.let { readOrNull { readTitle(it) } ?: return false }
		if (title != null && title.title.libraryId != id) {
			return false
		}

		database.savedTitleDao().delete(id, profileId)
		if (title != null) {
			val savedTitle = SavedTitle(profileId, id, title.savedAt, position = 0, title.title.item, title.title.show)
			database.savedTitleDao().add(listOf(savedTitle))
		}
		return true
	}

	private suspend fun writeProgress(profileId: String, id: String, value: JsonObject?): Boolean {
		val progress = value?.let { readOrNull { readProgress(it) } ?: return false }
		if (progress != null && progress.show.apiId != id) {
			return false
		}

		if (progress == null) {
			database.mediathekShowDao().resetPlaybackPosition(id, profileId)
		} else {
			database.mediathekShowDao().storeProgress(progress, profileId)
		}
		return true
	}

	private suspend fun writeHistoryEntry(profileId: String, id: String, value: JsonObject?): Boolean {
		val entry = value?.let { readOrNull { readHistoryEntry(it) } ?: return false }
		if (entry != null && entry.id != id) {
			return false
		}

		database.historyDao().delete(id, profileId)
		if (entry != null) {
			database.historyDao().add(listOf(HistoryRecord(profileId, entry)))
		}
		return true
	}

	private suspend fun writeCollection(profileId: String, id: String, value: JsonObject?): Boolean {
		val collection = value?.let { readOrNull { readCollection(it) } ?: return false }
		if (collection != null && collection.id != id) {
			return false
		}
		val collectionDao = database.collectionDao()

		if (collection == null) {
			collectionDao.delete(id, profileId)
		} else {
			// its shows stay
			collectionDao.deleteCollection(id, profileId)
			val order = collection.sortOrder ?: CollectionOrder.Added
			collectionDao.add(ShowCollection(profileId, id, collection.name, collection.createdAt, order))
		}
		return true
	}

	private suspend fun writeCollectionShow(profileId: String, id: String, value: JsonObject?): Boolean {
		val show = value?.let { readOrNull { readTitle(it) } ?: return false }
		val position = value?.let(::readPosition) ?: 0
		val collectionId = id.substringBefore('/')
		val libraryId = id.substringAfter('/')
		if (show != null && show.title.libraryId != libraryId) {
			return false
		}

		database.collectionDao().removeShow(collectionId, libraryId, profileId)
		if (show != null) {
			database.collectionDao().addShow(
				CollectionShow(profileId, collectionId, libraryId, show.savedAt, position, show.title.item, show.title.show)
			)
		}
		return true
	}

	/** @param read gets the value of the file and what is there already, @return null if this version can not read it */
	private fun <T : Any> writeSetting(
		target: Target,
		list: String,
		setting: Setting<List<T>>,
		changes: ListChanges,
		idOf: (T) -> String,
		read: (JsonObject, old: T?) -> T?
	) {
		// a worker can have changed them in the meantime
		setting.reload()
		changes.reload()
		val changesNow = changes.value.value
		val changesBefore = target.snapshot.changes[list].orEmpty()
		val entries = setting.value.value.associateByTo(LinkedHashMap(), idOf)
		val written = mutableMapOf<String, EntryChange>()

		target.inFile[list].orEmpty().forEach { (fileId, entry) ->
			val id = toLocalId(list, fileId)
			if (changesNow[id] != changesBefore[id]) {
				return@forEach
			}
			if (target.isNew(list, fileId, entry)) {
				if (!target.isAllowed(list, entry.value)) return@forEach
				if (entry.value == null) {
					entries.remove(id)
				} else {
					entries[id] = readOrNull { read(entry.value, entries[id]) }?.takeIf { idOf(it) == id } ?: return@forEach
				}
			}
			written[id] = entry.toChange()
		}

		if (entries.values.toList() != setting.value.value) {
			setting.set(entries.values.toList())
		}
		changes.set(changes.value.value + written)
	}
}

/** Nobody knows for which age these videos are, so no kids profile gets them. */
private fun isFromClassicSearch(list: String, value: JsonObject): Boolean = when (list) {
	SAVED, COLLECTION_SHOWS -> value["item"] == null
	PROGRESS -> !isFromCatalog((value["show"] as? JsonObject)?.text("id"))
	HISTORY -> !isFromCatalog(value.text("showId"))
	OWN_ROWS -> (value["search"] as? JsonObject)?.let { it.text("tab") == null } ?: false
	else -> false
}

private fun isFromCatalog(showId: String?): Boolean {
	val source = showId?.substringBefore(':', missingDelimiterValue = "")
	return Broadcaster.entries.any { it.key == source }
}

fun SyncEntry.toChange() = EntryChange(changedAt, changedBy, isDeleted)

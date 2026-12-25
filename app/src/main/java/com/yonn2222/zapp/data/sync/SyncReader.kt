package com.yonn2222.zapp.data.sync

import com.google.gson.JsonObject
import com.yonn2222.zapp.data.backup.BackupTitle
import com.yonn2222.zapp.data.backup.LATEST_MILLIS
import com.yonn2222.zapp.data.backup.capitalId
import com.yonn2222.zapp.data.backup.toBackup
import com.yonn2222.zapp.data.backup.toBackupJson
import com.yonn2222.zapp.data.library.ZappDatabase
import com.yonn2222.zapp.data.profiles.Profile
import com.yonn2222.zapp.data.search.OWN_ROW_PREFIX
import com.yonn2222.zapp.data.settings.AppSettings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import org.joda.time.DateTime


/**
 * What a profile has on this device.
 *
 * @param changes by the name of the list and the id on this device, to see later what has changed since then
 */
class ProfileSnapshot(val lists: SyncProfile = emptyMap(), val changes: Map<String, Map<String, EntryChange>> = emptyMap()) {

	/** For the first sync, see [keepEverything]. */
	fun keepingEverything(inFile: SyncProfile) = ProfileSnapshot(keepEverything(lists, inFile), changes)
}

/** Puts everything of a profile that is synced into the lists of the synced file. */
class SyncReader(private val database: ZappDatabase, private val settings: AppSettings, private val deviceId: String) {

	/** @param time used for entries that are older than the sync itself */
	private class Value(val json: JsonObject, val time: DateTime)

	suspend fun read(profile: Profile): ProfileSnapshot = withContext(Dispatchers.Default) {
		val settings = settings.boundTo(profile.id)
		val changes = database.syncDao().getChangesByList(profile.id) + mapOf(
			FOLLOWED to settings.followedSeriesChanges.value.value,
			OWN_ROWS to settings.ownRowsChanges.value.value,
			PROFILE to listOfNotNull(profile.change).associateBy { PROFILE }
		)
		val values = readDatabase(profile.id) + readSettings(settings) + readProfile(profile)

		ProfileSnapshot(
			lists = values.mapValues { (list, valuesOfList) -> toEntries(list, valuesOfList, changes[list].orEmpty()) },
			changes = changes
		)
	}

	/** @param snapshot of the same profile */
	suspend fun describe(profile: Profile, snapshot: ProfileSnapshot) = LocalProfile(
		id = profile.id,
		name = profile.name,
		isKids = profile.isKids,
		isEmpty = snapshot.lists.isEmpty,
		hasLocalData = settings.boundTo(profile.id).isAnythingStored || database.syncDao().hasLocalData(profile.id)
	)

	private suspend fun readDatabase(profileId: String): Map<String, Map<String, Value>> {
		val saved = database.savedTitleDao().getAll(profileId).first()
		val started = database.backupDao().getStartedShows(profileId).map { it.toBackup() }
		val history = database.historyDao().getAll(profileId).first().map { it.entry }
		val collections = database.collectionDao().getCollections(profileId).first()
		val collectionShows = database.collectionDao().getShows(profileId).first()

		return mapOf(
			SAVED to saved.associate {
				it.libraryId to Value(toBackupJson(BackupTitle(it.item, it.show, it.savedAt)), it.savedAt)
			},
			PROGRESS to started.associate { it.show.apiId to Value(toBackupJson(it), it.playedAt) },
			HISTORY to history.associate { it.id to Value(toBackupJson(it.toBackup()), it.end) },
			// the shows are a list of their own, so two devices can add some at the same time
			COLLECTIONS to collections.associate {
				it.id to Value(toBackupJson(it.toBackup(shows = emptyList())), it.createdAt)
			},
			COLLECTION_SHOWS to collectionShows.associate {
				val json = toBackupJson(BackupTitle(it.item, it.show, it.addedAt))
				json.addProperty(POSITION, it.position)
				"${it.collectionId}/${it.libraryId}" to Value(json, it.addedAt)
			}
		)
	}

	private fun readSettings(settings: AppSettings): Map<String, Map<String, Value>> = mapOf(
		FOLLOWED to settings.followedSeries.value.value.associate {
			it.item.libraryId to Value(followedJson(it.item), DateTime(0))
		},
		OWN_ROWS to settings.ownRows.value.value.associate { it.key to Value(toBackupJson(it.toBackup()), DateTime(0)) }
	)

	private fun readProfile(profile: Profile): Map<String, Map<String, Value>> {
		val json = profileJson(profile.name, profile.picture, profile.isKids)
		return mapOf(PROFILE to mapOf(PROFILE to Value(json, DateTime(0))))
	}

	private fun toEntries(list: String, values: Map<String, Value>, changes: Map<String, EntryChange>): SyncList {
		val present = values.map { (id, value) ->
			toFileId(list, id) to toEntry(changes[id] ?: EntryChange(value.time.millis), value.json)
		}
		val deleted = changes.filter { (id, change) -> change.isDeleted && id !in values }.map { (id, change) ->
			toFileId(list, id) to toEntry(change, value = null)
		}
		return (present + deleted).toMap()
	}

	/** Nobody could read a file with any other time. */
	private fun toEntry(change: EntryChange, value: JsonObject?) =
		SyncEntry(change.changedAt.coerceIn(0, LATEST_MILLIS), change.changedBy ?: deviceId, value)
}

/** By the name of the list and the id of the entry. */
suspend fun SyncDao.getChangesByList(profileId: String): Map<String, Map<String, EntryChange>> {
	return getChanges(profileId).groupBy { it.list }.mapValues { (_, changes) ->
		changes.associate { it.entryId to it.change }
	}
}

/** Random ids are written in capitals like in the backup. */
fun toFileId(list: String, id: String): String = when (list) {
	HISTORY, COLLECTIONS -> capitalId(id)
	OWN_ROWS -> capitalId(id.removePrefix(OWN_ROW_PREFIX))
	COLLECTION_SHOWS -> capitalId(id.substringBefore('/')) + id.removePrefix(id.substringBefore('/'))
	else -> id
}

fun toLocalId(list: String, id: String): String = when (list) {
	HISTORY, COLLECTIONS -> id.lowercase()
	OWN_ROWS -> OWN_ROW_PREFIX + id.lowercase()
	COLLECTION_SHOWS -> id.substringBefore('/').lowercase() + "/" + id.substringAfter('/')
	else -> id
}

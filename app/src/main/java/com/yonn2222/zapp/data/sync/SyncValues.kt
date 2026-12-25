package com.yonn2222.zapp.data.sync

import com.google.gson.JsonObject
import com.yonn2222.zapp.data.backup.capitalId
import com.yonn2222.zapp.data.backup.readCollection
import com.yonn2222.zapp.data.backup.readHistoryEntry
import com.yonn2222.zapp.data.backup.readItem
import com.yonn2222.zapp.data.backup.readProgress
import com.yonn2222.zapp.data.backup.readRow
import com.yonn2222.zapp.data.backup.readTitle
import com.yonn2222.zapp.data.backup.toBackup
import com.yonn2222.zapp.data.backup.toBackupJson
import com.yonn2222.zapp.data.backup.toOwnRow
import com.yonn2222.zapp.data.catalog.CatalogItem
import com.yonn2222.zapp.data.collections.CollectionOrder
import timber.log.Timber

/** In front of the position in the value of a show of a collection. */
const val POSITION = "position"

/**
 * Prepares the changes of this device for [merge]: an entry that replaces an older one of the file only
 * changes the fields that are different here. Everything a newer app has added to it stays.
 */
fun SyncFile.keepingUnknownFields(inFile: SyncFile): SyncFile = copy(
	profiles = profiles.mapValues { (profileId, lists) ->
		lists.mapValues { (list, entries) ->
			entries.mapValues { (id, entry) -> keepUnknownFields(list, entry, inFile.profiles[profileId]?.get(list)?.get(id)) }
		}
	}
)

private fun keepUnknownFields(list: String, entry: SyncEntry, inFile: SyncEntry?): SyncEntry {
	val isReplaced = inFile != null && !entry.isSameChange(inFile) && newest(inFile, entry) === entry
	if (!isReplaced || inFile.value == null || entry.value == null) {
		return entry
	}

	val understood = understand(list, inFile.value) ?: JsonObject()
	return entry.copy(value = changeFields(inFile.value, understood, entry.value), others = inFile.others)
}

/**
 * @param old value in the file
 * @param understood the same as this app would write it
 * @param new value on this device
 */
fun changeFields(old: JsonObject, understood: JsonObject, new: JsonObject): JsonObject {
	val result = old.deepCopy()
	(understood.keySet() - new.keySet()).forEach { result.remove(it) }

	new.entrySet().forEach { (key, value) ->
		val oldValue = result[key]
		if (value is JsonObject && oldValue is JsonObject) {
			result.add(key, changeFields(oldValue, understood[key] as? JsonObject ?: JsonObject(), value))
		} else if (value != understood[key]) {
			result.add(key, value)
		}
	}
	return result
}

/** @return null if this version can not read it */
private fun understand(list: String, value: JsonObject): JsonObject? = readOrNull {
	when (list) {
		PROFILE -> profileJson(value.text("name").orEmpty(), value.text("picture").orEmpty(), value.flag("isKids") == true)
		SAVED -> readTitle(value)?.let(::toBackupJson)
		PROGRESS -> readProgress(value)?.let(::toBackupJson)
		HISTORY -> readHistoryEntry(value)?.let { toBackupJson(it.toBackup()) }
		FOLLOWED -> readItem(value["item"])?.let(::followedJson)
		OWN_ROWS -> readRow(value)?.let { toBackupJson(it.toOwnRow().toBackup()) }
		COLLECTIONS -> readCollection(value).let {
			toBackupJson(it.copy(id = capitalId(it.id), sortOrder = it.sortOrder ?: CollectionOrder.Added, shows = emptyList()))
		}

		COLLECTION_SHOWS -> readTitle(value)?.let {
			toBackupJson(it).apply { addProperty(POSITION, readPosition(value)) }
		}

		else -> null
	}
}

fun profileJson(name: String, picture: String, isKids: Boolean) = JsonObject().apply {
	addProperty("name", name)
	addProperty("picture", picture)
	addProperty("isKids", isKids)
}

fun followedJson(item: CatalogItem) = JsonObject().apply { add("item", toBackupJson(item)) }

fun readPosition(value: JsonObject): Int = readOrNull { value[POSITION].asInt } ?: 0

/** One damaged entry must not stop the others. */
fun <T : Any> readOrNull(read: () -> T?): T? = try {
	read()
} catch (e: RuntimeException) {
	// without the exception, its text can contain pieces of the entry
	Timber.w("could not read an entry: %s", e.javaClass.simpleName)
	null
}

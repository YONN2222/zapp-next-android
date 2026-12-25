package com.yonn2222.zapp.data.sync

import androidx.annotation.Keep
import androidx.room.Embedded
import androidx.room.Entity
import com.yonn2222.zapp.data.settings.Setting

/**
 * When something was changed or deleted. Stored for everything that can be synced.
 *
 * @param changedAt in milliseconds since 1970, always later than the change before, even if the clock was wrong
 * @param changedBy id of the device in the synced file, null for a change of this device that is not in the file yet
 */
@Keep
data class EntryChange(val changedAt: Long, val changedBy: String? = null, val isDeleted: Boolean = false) {

	fun next(isDeleted: Boolean = false, now: Long = System.currentTimeMillis()) =
		EntryChange(maxOf(now, changedAt + 1), changedBy = null, isDeleted)
}

/** The [EntryChange] of a row of the database. Written by triggers, see [createSyncTriggers]. */
@Entity(tableName = "SyncChange", primaryKeys = ["profileId", "list", "entryId"])
data class SyncChange(
	val profileId: String,

	/** Name of the list in the synced file. */
	val list: String,
	val entryId: String,

	@Embedded
	val change: EntryChange
)

/** The changes of a setting that is a list, by the ids of its entries. */
typealias ListChanges = Setting<Map<String, EntryChange>>

/** @param old the entries by their id before and [new] after somebody has changed the list */
fun ListChanges.note(old: Map<String, Any>, new: Map<String, Any>) {
	val changedIds = (old.keys + new.keys).filter { old[it] != new[it] }
	if (changedIds.isEmpty()) {
		return
	}

	// a worker has an instance of its own
	reload()
	val known = value.value
	set(known + changedIds.associateWith { id -> (known[id] ?: EntryChange(0)).next(isDeleted = id !in new) })
}

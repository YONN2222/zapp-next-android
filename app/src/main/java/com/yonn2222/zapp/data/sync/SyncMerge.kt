package com.yonn2222.zapp.data.sync

import com.google.gson.JsonObject
import com.yonn2222.zapp.data.backup.LATEST_MILLIS

// The iOS app merges in the same way and is tested with the same examples, see "sync" in the test resources.

/**
 * The newest change of every entry. The order of the files does not matter, except for what only a newer
 * app understands: that has no time, so the one of [first] stays.
 */
fun merge(first: SyncFile, second: SyncFile): SyncFile {
	val profiles = mergeMaps(first.profiles, second.profiles, ::mergeProfiles)
		.mapValues { (_, profile) -> if (profile.isDeleted) onlyDeletion(profile) else withoutEmptyLists(profile) }
		.filterValues { it.isNotEmpty() }

	val others = mergeOthers(first.others, second.others)
	(others["profiles"] as? JsonObject)?.let { left -> profiles.filterValues { it.isDeleted }.keys.forEach(left::remove) }
	return SyncFile(profiles, others)
}

/** Nothing brings a deleted profile back. */
private fun mergeProfiles(first: SyncProfile, second: SyncProfile): SyncProfile {
	val deletions = listOf(first, second).filter { it.isDeleted }.mapNotNull { it.profileEntry }

	return if (deletions.isEmpty()) {
		mergeMaps(first, second) { firstList, secondList -> mergeMaps(firstList, secondList, ::newest) }
	} else {
		mapOf(PROFILE to mapOf(PROFILE to deletions.reduce(::newest)))
	}
}

/** None of the data of a deleted profile stays. */
private fun onlyDeletion(profile: SyncProfile): SyncProfile = mapOf(PROFILE to mapOf(PROFILE to profile.profileEntry!!))

/** Two devices can change something in the same millisecond, then the id of the device decides. */
fun newest(first: SyncEntry, second: SyncEntry): SyncEntry {
	val order = compareBy<SyncEntry>({ it.changedAt }, { it.changedBy })
	return if (order.compare(second, first) > 0) second else first
}

private fun <T> mergeMaps(first: Map<String, T>, second: Map<String, T>, merge: (T, T) -> T): Map<String, T> {
	return first + second.mapValues { (key, value) -> first[key]?.let { merge(it, value) } ?: value }
}

private fun mergeOthers(first: JsonObject, second: JsonObject): JsonObject {
	val result = first.deepCopy()

	second.entrySet().forEach { (key, value) ->
		val known = result[key]
		if (known == null) {
			result.add(key, value)
		} else if (known is JsonObject && value is JsonObject) {
			result.add(key, mergeOthers(known, value))
		}
	}
	return result
}

private fun withoutEmptyLists(profile: SyncProfile): SyncProfile = profile.filterValues { it.isNotEmpty() }

/**
 * A profile that joins one of the file for the first time loses nothing: what it has stays, even if another
 * device has deleted the same thing later. And what was deleted here before is not deleted there.
 */
fun keepEverything(local: SyncProfile, inFile: SyncProfile): SyncProfile = local.mapValues { (name, list) ->
	list.filterValues { !it.isDeleted }.mapValues { (id, entry) ->
		val other = inFile[name]?.get(id)
		if (other != null && other.isDeleted && other.changedAt >= entry.changedAt) {
			entry.copy(changedAt = (other.changedAt + 1).coerceAtMost(LATEST_MILLIS))
		} else {
			entry
		}
	}
}

package com.yonn2222.zapp.data.sync

import com.yonn2222.zapp.data.profiles.PROFILE_PICTURES
import com.yonn2222.zapp.data.profiles.Profile
import com.yonn2222.zapp.data.profiles.ProfileStore

/** Adds, changes and deletes the profiles of this device as in the synced file. Use it on the main thread. */
class SyncedProfiles(private val profiles: ProfileStore, private val state: SyncState, private val writer: SyncWriter) {

	/**
	 * @param readsAll also what is on this device already, a newer version of the app understands more of it
	 * @return a problem if there is no room for all profiles
	 */
	suspend fun bringToDevice(merged: SyncFile, snapshots: Map<String, ProfileSnapshot>, readsAll: Boolean): SyncProblem? {
		val profileIds = state.links.value.value.entries.associate { (id, fileId) -> fileId to id }
		var problem: SyncProblem? = null

		merged.profiles.forEach { (fileId, lists) ->
			val profileId = profileIds[fileId]
			val entry = lists.profileEntry

			if (profileId in state.onlyHere.value.value) {
				return@forEach
			}
			if (lists.isDeleted) {
				profileId?.let(::deleteProfile)
				return@forEach
			}
			// the user can have deleted it a moment ago
			val isUnknown = profileId == null && (!isReadable(entry) || fileId in state.deletedProfiles.value.value)
			if (isUnknown) {
				return@forEach
			}

			val id = profileId ?: createProfile(entry!!)?.also { state.links.set(state.links.value.value + (it to fileId)) }
			if (id == null) {
				problem = SyncProblem.TooManyProfiles
			} else {
				val snapshot = snapshots[id] ?: ProfileSnapshot()
				writer.write(id, profiles.isKids(id), snapshot, lists, readsAll)
				entry?.let { updateProfile(id, snapshot, it, readsAll) }
			}
		}
		return problem
	}

	/** One that has to stay belongs only to this device from now on. */
	private fun deleteProfile(profileId: String) {
		state.forgetProfile(profileId)
		if (!profiles.deleteSynced(profileId)) {
			state.onlyHere.set(state.onlyHere.value.value + profileId)
		}
	}

	/** If it does not say whether it is for children, it must not become one for adults. */
	private fun isReadable(entry: SyncEntry?): Boolean {
		return !entry?.value?.text("name").isNullOrBlank() && entry.value.flag("isKids") != null
	}

	/** @return null if there is no room */
	private fun createProfile(entry: SyncEntry): String? {
		val value = entry.value ?: return null
		val picture = value.text("picture").takeIf { it in PROFILE_PICTURES } ?: profiles.nextPicture

		return profiles.createSynced(
			name = value.text("name").orEmpty(),
			picture = picture,
			isKids = value.flag("isKids") == true,
			change = entry.toChange()
		)?.id
	}

	private fun updateProfile(profileId: String, snapshot: ProfileSnapshot, entry: SyncEntry, readsAll: Boolean) {
		val profile = profiles.profiles.value.find { it.id == profileId } ?: return
		val isUntouched = profile.change == snapshot.changes[PROFILE]?.get(PROFILE)

		if (isUntouched && (readsAll || profile.change != entry.toChange())) {
			takeOver(profile, entry)
		}
	}

	/** Name and picture of the file. */
	fun takeOver(profile: Profile, entry: SyncEntry) = profiles.updateSynced(
		id = profile.id,
		name = entry.value?.text("name").orEmpty(),
		picture = entry.value?.text("picture").takeIf { it in PROFILE_PICTURES } ?: profile.picture,
		change = entry.toChange()
	)
}

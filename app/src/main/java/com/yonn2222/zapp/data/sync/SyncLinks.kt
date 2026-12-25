package com.yonn2222.zapp.data.sync

import java.text.Normalizer

/** What the first profile is called in every language of both apps, until somebody changes it. */
private val DEFAULT_NAMES = setOf("mein profil", "my profile")

/**
 * A profile on this device.
 *
 * @param isEmpty nothing is saved, watched or followed, and it has no collection and no own row
 * @param hasLocalData something that is not synced: a download, a reminder, a search or a changed setting
 */
data class LocalProfile(
	val id: String,
	val name: String,
	val isKids: Boolean,
	val isEmpty: Boolean,
	val hasLocalData: Boolean = false
) {
	/** The one every new device starts with, it can become one of the file without losing anything. */
	val isNew: Boolean
		get() = isEmpty && !isKids && comparableName(name) in DEFAULT_NAMES

	/** Nobody would miss it. */
	val isUnused: Boolean
		get() = isNew && !hasLocalData
}

/** Without anything but its name and picture. */
val SyncProfile.isEmpty: Boolean
	get() = filterKeys { it != PROFILE }.values.all { list -> list.values.all { it.isDeleted } }

/**
 * Finds out which profile of the device is which one in the file. Unknown ones belong together if they
 * have the same name and both are for children or both are not.
 *
 * @param links what is already known, ids on the device to ids in the file. If the file does not know the id,
 * because somebody has started a new one, the name counts too.
 * @param onlyHere profiles that stay on the device, they never get a new id
 * @param deletedHere ids in the file. The file may not know that yet, but nobody joins them any more.
 * @return the same for all [profiles]. Missing are only those of [onlyHere] and empty ones, which are not
 * written before there is something in them.
 */
fun linkProfiles(
	profiles: List<LocalProfile>,
	links: Map<String, String>,
	onlyHere: Set<String>,
	deletedHere: Set<String>,
	file: SyncFile,
	createId: () -> String
): Map<String, String> {
	val result = links.filter { (id, fileId) -> fileId in file.profiles && profiles.any { it.id == id } }.toMutableMap()

	profiles.filter { it.id !in result }.forEach { profile ->
		val sameProfile = file.profiles.toSortedMap().entries.find { (id, other) ->
			id !in result.values && id !in deletedHere && isSameProfile(profile, other)
		}

		if (sameProfile != null) {
			result[profile.id] = sameProfile.key
		} else if (profile.id in links) {
			result[profile.id] = links.getValue(profile.id)
		} else if (profile.id !in onlyHere && !profile.isEmpty) {
			result[profile.id] = createId()
		}
	}
	return result
}

/**
 * If the open profile is the one every new device starts with, it becomes one of the file. Somebody has to
 * say which.
 *
 * @param links see [linkProfiles]
 * @return ids in the file, without those of children, because they have no settings. Empty if there is no choice.
 */
fun profilesToChoose(openProfile: LocalProfile, links: Map<String, String>, file: SyncFile): List<String> {
	if (!openProfile.isNew || openProfile.id in links) {
		return emptyList()
	}

	return file.profiles
		.filterValues { profile -> profile.profileEntry?.value?.flag("isKids") == false }
		.keys.filter { it !in links.values }.sorted()
}

private fun isSameProfile(profile: LocalProfile, other: SyncProfile): Boolean {
	val value = other.profileEntry?.value ?: return false

	return comparableName(value.text("name").orEmpty()) == comparableName(profile.name) &&
		value.flag("isKids") == profile.isKids
}

/** The default names are the same one, and so are "ü" as one character and as "u" with two dots. */
private fun comparableName(name: String): String {
	val comparable = Normalizer.normalize(name, Normalizer.Form.NFC).trim().lowercase()
	return if (comparable in DEFAULT_NAMES) DEFAULT_NAMES.first() else comparable
}

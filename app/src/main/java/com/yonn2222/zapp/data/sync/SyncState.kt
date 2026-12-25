package com.yonn2222.zapp.data.sync

import android.content.Context
import androidx.annotation.Keep
import com.google.gson.reflect.TypeToken
import com.yonn2222.zapp.BuildConfig
import com.yonn2222.zapp.data.settings.Setting
import com.yonn2222.zapp.data.settings.SettingsStorage
import java.util.UUID
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.minutes

private val FIRST_WAIT = 15.minutes
private val LONGEST_WAIT = 1.days

/** A [SyncAccount] whose password only this device can read. */
@Keep
data class StoredAccount(
	val folderUrl: String,
	val name: String,
	val encryptedPassword: String,
	val nextcloudUrl: String?
)

/**
 * @param file version of the file on the server
 * @param problem that did not stop the sync and is still there as long as nothing changes
 */
@Keep
data class SeenVersion(val file: String, val problem: SyncProblem?, val app: Int = BuildConfig.VERSION_CODE)

/** @param count in a row */
@Keep
data class SyncFailures(val count: Int, val lastAt: Long, val app: Int = BuildConfig.VERSION_CODE)

/**
 * Everything about the sync that belongs to this device. Its file is no part of the backups of the
 * system: another device has another key and is another device.
 */
class SyncState(context: Context) {

	private val storage = SettingsStorage({ context.getSharedPreferences("sync", Context.MODE_PRIVATE) })

	/** Null as long as nothing is connected. */
	val account: Setting<StoredAccount?> = storage.json("account", null, StoredAccount::class.java)

	/** Ids of the profiles on this device to their ids in the file. */
	val links: Setting<Map<String, String>> =
		storage.json("links", emptyMap(), object : TypeToken<Map<String, String>>() {}.type)

	/** Ids of profiles that stay on this device. */
	val onlyHere = storage.keySet("only_here")

	/** Ids of profiles that were only here and have not been synced again yet. */
	val comingBack = storage.keySet("coming_back")

	/** By the id in the file. Kept for ever, so a new file does not bring any of them back. */
	val deletedProfiles: Setting<Map<String, EntryChange>> =
		storage.json("deleted_profiles", emptyMap(), object : TypeToken<Map<String, EntryChange>>() {}.type)

	val lastSyncAt: Setting<Long> = storage.json("last_sync_at", 0L, Long::class.javaObjectType)

	/** Version of the app that was the last one to sync, 0 for none. */
	val lastApp: Setting<Int> = storage.json("last_app", 0, Int::class.javaObjectType)

	/** A newer app can understand more of what is there already. */
	val isUpdated: Boolean
		get() = lastApp.value.value !in listOf(0, BuildConfig.VERSION_CODE)

	/** The file that is completely on this device, null if it has to be read again. */
	var seenVersion: SeenVersion?
		get() = storedSeenVersion.value.value?.takeIf { it.app == BuildConfig.VERSION_CODE }
		set(value) = storedSeenVersion.set(value)

	private val storedSeenVersion: Setting<SeenVersion?> = storage.json("seen_version", null, SeenVersion::class.java)

	/** Of the last try, null if it went well. */
	val problem = storage.undecidedChoice("problem", SyncProblem.entries)

	/** In a row. */
	val refusedSignIns: Setting<Int> = storage.json("refused_sign_ins", 0, Int::class.javaObjectType)

	private val failures: Setting<SyncFailures?> = storage.json("failures", null, SyncFailures::class.java)

	private val storedDeviceId: Setting<String> = storage.json("device_id", "", String::class.java)

	/** Says nothing about the device, but is always the same. */
	val deviceId: String
		get() {
			if (storedDeviceId.value.value.isEmpty()) {
				storedDeviceId.set(UUID.randomUUID().toString().take(8))
			}
			return storedDeviceId.value.value
		}

	/** @return true if the profile is also on other devices or will be */
	fun isSynced(profileId: String): Boolean =
		account.value.value != null && profileId in links.value.value && profileId !in onlyHere.value.value

	/** Call this when the user deletes a profile. */
	fun noteDeletedProfile(profileId: String) {
		if (isSynced(profileId)) {
			val deletion = EntryChange(System.currentTimeMillis(), isDeleted = true)
			deletedProfiles.set(deletedProfiles.value.value + (links.value.value.getValue(profileId) to deletion))
		}
		forgetProfile(profileId)
		onlyHere.set(onlyHere.value.value - profileId)
		comingBack.set(comingBack.value.value - profileId)
		// there can be room for another one now
		seenVersion = null
	}

	/** Remembers what is deleted in the file. */
	fun noteDeletions(file: SyncFile) {
		val deletions = file.profiles.filterValues { it.isDeleted }.mapValues { (_, lists) -> lists.profileEntry!!.toChange() }
		deletedProfiles.set(deletedProfiles.value.value + deletions)
	}

	fun setSynced(profileId: String, isSynced: Boolean) =
		setOnlyHere(if (isSynced) onlyHere.value.value - profileId else onlyHere.value.value + profileId)

	/** One that is synced again may have missed something. */
	fun setOnlyHere(profileIds: Set<String>) {
		comingBack.set(comingBack.value.value + (onlyHere.value.value - profileIds) - profileIds)
		onlyHere.set(profileIds)
		seenVersion = null
	}

	fun forgetProfile(profileId: String) = links.set(links.value.value - profileId)

	fun noteFailure(now: Long) = failures.set(SyncFailures((currentFailures?.count ?: 0) + 1, now))

	fun forgetFailures() = listOf(failures, refusedSignIns).forEach { it.reset() }

	/** Longer after every failure. A newer app tries at once, it can have solved the problem. */
	fun isWaiting(now: Long): Boolean {
		val failures = currentFailures ?: return false
		val wait = (FIRST_WAIT * (1 shl (failures.count - 1).coerceAtMost(10))).coerceAtMost(LONGEST_WAIT)

		// below 0 the clock was wrong before
		return now - failures.lastAt in 0 until wait.inWholeMilliseconds
	}

	private val currentFailures: SyncFailures?
		get() = failures.value.value?.takeIf { it.app == BuildConfig.VERSION_CODE }

	/** What stays on this device stays there, also with the next account. */
	fun forgetAccount() {
		listOf(account, links, comingBack, deletedProfiles, lastSyncAt, storedSeenVersion, problem, refusedSignIns, failures)
			.forEach { it.reset() }
	}
}

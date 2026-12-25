package com.yonn2222.zapp.data.sync

import com.yonn2222.zapp.BuildConfig
import com.yonn2222.zapp.data.profiles.Profile
import com.yonn2222.zapp.data.profiles.ProfileStore
import java.io.IOException
import java.util.UUID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okio.utf8Size

/** Reads the file, merges it with this device, writes it and brings the result onto the device. */
class SyncRun(
	private val profiles: ProfileStore,
	private val state: SyncState,
	private val reader: SyncReader,
	private val writer: SyncWriter,
	private val syncedProfiles: SyncedProfiles
) {

	private val profilesToSync: List<Profile>
		get() = profiles.profiles.value.filter { it.id !in state.onlyHere.value.value }

	/**
	 * @param hasNewChanges on this device, otherwise an unchanged file does not have to be loaded
	 * @return a problem that did not stop it
	 * @throws ChangedMeanwhileException if another device was faster
	 * @throws IOException
	 */
	suspend fun syncOnce(remoteFile: WebDavFile, hasNewChanges: Boolean): SyncProblem? {
		val seen = state.seenVersion.takeIf { !hasNewChanges }
		val remote = remoteFile.read(seen?.file)
		if (remote != null && remote.text == null) {
			deleteUnusedProfile()
			return seen?.problem
		}

		val file = readFile(remote) ?: SyncFile()
		val snapshots = profilesToSync.associate { it.id to reader.read(it) }.toMutableMap()
		val known = knownLinks(file)
		val links = linkProfiles(
			profiles = profiles.profiles.value.map { reader.describe(it, snapshots[it.id] ?: ProfileSnapshot()) },
			links = known,
			onlyHere = state.onlyHere.value.value,
			deletedHere = state.deletedProfiles.value.value.keys,
			file = file,
			createId = ::createFileId
		)
		val joined = links.filter { (id, fileId) -> known[id] != fileId }
		profilesToSync.filter { it.id in joined }.forEach { profile ->
			writer.forgetDeletions(profile.id)
			snapshots[profile.id] = reader.read(profile).keepingEverything(file.profiles[links[profile.id]].orEmpty())
		}
		val sent = snapshots.filterKeys { it in links }

		val merged = withContext(Dispatchers.Default) { merge(file, toFile(sent, links).keepingUnknownFields(file)) }
		val newText = if (merged == file) null else withContext(Dispatchers.Default) { merged.toJson() }
		if (sent.keys.any { id -> profilesToSync.none { it.id == id } }) {
			// deleted or switched off in the meantime, before anybody could note its id
			throw ChangedMeanwhileException()
		}

		val version = if (newText == null) {
			remote?.version
		} else {
			// a new profile has to keep its id, even if the app ends before the answer arrives
			state.links.set(ofExistingProfiles(known + links.filterValues { it !in file.profiles }))
			try {
				remoteFile.write(newText, remote?.version)
			} catch (e: ChangedMeanwhileException) {
				throw e
			} catch (e: IOException) {
				// for example because the cloud is full: what the others have changed still arrives
				syncedProfiles.bringToDevice(merged.onlyFrom(file, except = joined.values), sent, readsAll = false)
				throw e
			}
		}

		state.links.set(ofExistingProfiles(links))
		state.noteDeletions(merged)
		val problem = syncedProfiles.bringToDevice(merged, sent, readsAll = state.isUpdated)
			?: SyncProblem.AlmostTooLarge.takeIf { (newText ?: remote?.text).orEmpty().utf8Size() > ALMOST_TOO_LARGE }
		deleteUnusedProfile()
		state.comingBack.set(state.comingBack.value.value - snapshots.keys)
		state.seenVersion = version?.let { SeenVersion(it, problem) }
		state.lastApp.set(BuildConfig.VERSION_CODE)
		return problem
	}

	/** A profile that was only here while another device has deleted it becomes a new one. */
	private fun knownLinks(file: SyncFile): Map<String, String> = state.links.value.value.filterNot { (id, fileId) ->
		id in state.comingBack.value.value && file.profiles[fileId]?.isDeleted == true
	}

	/** One of them can have been deleted in the meantime. */
	private fun ofExistingProfiles(links: Map<String, String>) =
		links.filterKeys { id -> profiles.profiles.value.any { it.id == id } }

	private fun toFile(sent: Map<String, ProfileSnapshot>, links: Map<String, String>): SyncFile {
		val deletions = state.deletedProfiles.value.value.mapValues { (_, change) ->
			mapOf(PROFILE to mapOf(PROFILE to SyncEntry(change.changedAt, change.changedBy ?: state.deviceId, value = null)))
		}
		return SyncFile(sent.entries.associate { (id, snapshot) -> links.getValue(id) to snapshot.lists } + deletions)
	}

	/** The one this device has started with. The open one stays until somebody opens another. */
	private suspend fun deleteUnusedProfile() {
		val links = state.links.value.value
		val unusedProfile = profilesToSync
			.filter { it.id !in links && it.id != profiles.activeId.value }
			.find { reader.describe(it, reader.read(it)).isUnused }

		if (links.isNotEmpty() && unusedProfile != null) {
			profiles.deleteSynced(unusedProfile.id)
		}
	}

	private fun createFileId() = UUID.randomUUID().toString().uppercase()
}

suspend fun readFile(remote: RemoteFile?): SyncFile? {
	val text = remote?.text ?: return null
	return withContext(Dispatchers.Default) { readSyncFile(text) }
}

/** Without what was changed on this device, that still has to be sent. */
private fun SyncFile.onlyFrom(file: SyncFile, except: Collection<String>) = SyncFile(
	(profiles - except.toSet()).mapValues { (profileId, lists) ->
		lists.mapValues { (list, entries) ->
			entries.filter { (id, entry) -> entry.isSameChange(file.profiles[profileId]?.get(list)?.get(id)) }
		}
	}
)

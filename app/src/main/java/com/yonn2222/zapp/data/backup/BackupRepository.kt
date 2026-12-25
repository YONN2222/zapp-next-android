package com.yonn2222.zapp.data.backup

import android.content.Context
import androidx.room.withTransaction
import com.yonn2222.zapp.R
import com.yonn2222.zapp.data.collections.CollectionOrder
import com.yonn2222.zapp.data.collections.CollectionShow
import com.yonn2222.zapp.data.collections.MAX_COLLECTIONS
import com.yonn2222.zapp.data.collections.ShowCollection
import com.yonn2222.zapp.data.follow.FollowedSeries
import com.yonn2222.zapp.data.follow.followedSeriesLock
import com.yonn2222.zapp.data.history.HistoryRecord
import com.yonn2222.zapp.data.library.SavedTitle
import com.yonn2222.zapp.data.library.ZappDatabase
import com.yonn2222.zapp.data.profiles.MAX_PROFILES
import com.yonn2222.zapp.data.profiles.PROFILE_PICTURES
import com.yonn2222.zapp.data.profiles.Profile
import com.yonn2222.zapp.data.profiles.ProfileStore

import com.yonn2222.zapp.data.settings.AppSettings
import kotlinx.coroutines.flow.first
import org.joda.time.DateTime

/**
 * What an import does with one profile of the file. The page shows it before anything happens.
 *
 * @param target the profile with the same name on this device, null adds a new one
 */
class BackupChange(
	val profile: BackupProfile,
	val target: Profile?,
	val newSaved: Int,
	val newProgress: Int,
	val newHistory: Int
)

class TooManyProfilesException : Exception("There would be more than $MAX_PROFILES profiles.")

class PinMissingException : Exception("A new kids profile needs a PIN.")

/** Puts everything of the profiles into one file and back. Use it on the main thread like [ProfileStore]. */
class BackupRepository(
	private val context: Context,
	private val database: ZappDatabase,
	private val profiles: ProfileStore,
	private val settings: AppSettings
) {

	/** @param profileId null for all profiles */
	suspend fun create(profileId: String? = null, now: DateTime = DateTime.now()) = BackupFile(
		createdAt = now,
		device = settings.deviceToJson(),
		profiles = profiles.profiles.value.filter { profileId == null || it.id == profileId }.map { toBackup(it) }
	)

	suspend fun findChanges(file: BackupFile): List<BackupChange> = file.profiles.map { profile ->
		val target = profiles.profiles.value.find {
			it.name.equals(profile.name, ignoreCase = true) && it.isKids == profile.isKids
		}
		val savedIds = target?.let { getSavedTitles(it.id) }.orEmpty().map { it.libraryId }
		val historyIds = target?.let { getHistory(it.id) }.orEmpty().map { it.entry.id }

		BackupChange(
			profile = profile,
			target = target,
			newSaved = profile.saved.count { it.title.libraryId !in savedIds },
			newProgress = findNewerProgress(profile, target?.id).size,
			newHistory = profile.history.count { it.id !in historyIds }
		)
	}

	/**
	 * Only adds: nothing on the device is removed, and the newer progress wins. Either everything is
	 * imported or, with an exception, nothing.
	 */
	suspend fun import(file: BackupFile, changes: List<BackupChange>) {
		val added = changes.filter { it.target == null }
		if (profiles.profiles.value.size + added.size > MAX_PROFILES) {
			throw TooManyProfilesException()
		}
		if (added.any { it.profile.isKids } && !profiles.kidsPin.isSet.value) {
			throw PinMissingException()
		}

		val newIds = mutableListOf<String>()
		val targets = changes.map { change ->
			val id = change.target?.id ?: createProfile(change.profile).id.also(newIds::add)
			change.profile to id
		}

		try {
			database.withTransaction { targets.forEach { (profile, id) -> addToDatabase(profile, id) } }
		} catch (e: Exception) {
			newIds.forEach(profiles::delete)
			throw e
		}
		targets.forEach { (profile, id) -> addToSettings(profile, settings.of(id)) }
		settings.addMissingToDevice(file.device)
	}

	private suspend fun toBackup(profile: Profile): BackupProfile {
		// reading takes a moment, and the active profile can change meanwhile
		val settings = settings.boundTo(profile.id)
		val collections = database.collectionDao().getCollections(profile.id).first()
		val showsOfCollections = database.collectionDao().getShows(profile.id).first().groupBy { it.collectionId }

		return BackupProfile(
			name = profile.name,
			picture = profile.picture,
			isKids = profile.isKids,
			settings = settings.profileToJson(),
			ownRows = settings.ownRows.value.value.map { it.toBackup() },
			saved = getSavedTitles(profile.id).map { BackupTitle(it.item, it.show, it.savedAt) },
			progress = database.backupDao().getStartedShows(profile.id).map { it.toBackup() },
			history = getHistory(profile.id).map { it.entry.toBackup() },
			followed = settings.followedSeries.value.value.map { it.item }.reversed().ifEmpty { null },
			collections = collections.map { it.toBackup(showsOfCollections[it.id].orEmpty()) }.ifEmpty { null }
		)
	}

	private fun createProfile(profile: BackupProfile): Profile {
		return checkNotNull(
			profiles.create(
				name = profile.name.ifBlank { context.getString(R.string.my_profile) },
				picture = profile.picture.takeIf { it in PROFILE_PICTURES } ?: profiles.nextPicture,
				isKids = profile.isKids
			)
		)
	}

	private suspend fun addToDatabase(profile: BackupProfile, id: String) {
		addSavedTitles(profile, id)
		addProgress(profile, id)
		// known ones stay as they are
		database.historyDao().add(profile.history.map { HistoryRecord(id, it) })
		profile.collections.orEmpty().forEach { addCollection(it, id) }
	}

	/** At the end of the list, also if they were saved later than others. */
	private suspend fun addSavedTitles(profile: BackupProfile, id: String) {
		val lastPosition = getSavedTitles(id).lastOrNull()?.position ?: 0

		database.savedTitleDao().add(
			profile.saved.mapIndexed { index, saved ->
				val title = saved.title
				SavedTitle(id, title.libraryId, saved.savedAt, lastPosition - 1 - index, title.item, title.show)
			}
		)
	}

	private suspend fun addProgress(profile: BackupProfile, id: String) {
		findNewerProgress(profile, id).forEach { database.mediathekShowDao().storeProgress(it, id) }
	}

	/** @param profileId null for a new profile */
	private suspend fun findNewerProgress(profile: BackupProfile, profileId: String?): List<BackupProgress> {
		val known = profileId?.let { database.backupDao().getStartedShows(it) }.orEmpty()
			.associate { it.show.apiId to it.lastPlayedBackAt }

		return profile.progress
			.filter { it.position > 0 }
			.distinctBy { it.show.apiId }
			.filter { progress -> known[progress.show.apiId]?.isBefore(progress.playedAt) ?: (progress.show.apiId !in known) }
	}

	/** A known collection only gets the shows it does not have yet. */
	private suspend fun addCollection(collection: BackupCollection, profileId: String) {
		val dao = database.collectionDao()
		val isKnown = dao.getCollections(profileId).first().any { it.id == collection.id }

		if (!isKnown) {
			if (dao.count(profileId) >= MAX_COLLECTIONS) {
				return
			}
			val order = collection.sortOrder ?: CollectionOrder.Added
			dao.add(ShowCollection(profileId, collection.id, collection.name, collection.createdAt, order))
		}

		val shows = dao.getShows(profileId).first().filter { it.collectionId == collection.id }
		val nextPosition = (shows.lastOrNull()?.position ?: -1) + 1
		collection.shows.forEachIndexed { index, show ->
			val title = show.title
			dao.addShow(
				CollectionShow(
					profileId, collection.id, title.libraryId, show.savedAt, nextPosition + index, title.item, title.show
				)
			)
		}
	}

	private fun addToSettings(profile: BackupProfile, target: AppSettings) {
		target.addMissingToProfile(profile.settings)

		// the limit is only for adding by hand: a row cut off here would be deleted on all synced devices
		val rows = target.ownRows.value.value + profile.ownRows.map { it.toOwnRow() }
		target.ownRows.set(rows.distinctBy { it.key })

		synchronized(followedSeriesLock) {
			target.followedSeries.reload()
			val followed = target.followedSeries.value.value + profile.followed.orEmpty().reversed().map { FollowedSeries(it) }
			target.followedSeries.set(followed.distinctBy { it.item.libraryId })
		}
	}

	private suspend fun getSavedTitles(profileId: String) = database.savedTitleDao().getAll(profileId).first()

	private suspend fun getHistory(profileId: String) = database.historyDao().getAll(profileId).first()
}

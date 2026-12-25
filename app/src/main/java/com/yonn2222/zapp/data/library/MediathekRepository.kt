package com.yonn2222.zapp.data.library

import com.yonn2222.zapp.data.catalog.CatalogItem
import com.yonn2222.zapp.data.catalog.united.lastPlayed
import com.yonn2222.zapp.data.profiles.ActiveProfile
import com.yonn2222.zapp.download.DownloadError
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import org.joda.time.DateTime

/** Shows of the active profile: started, finished and downloaded. */
class MediathekRepository(database: ZappDatabase, private val activeProfile: ActiveProfile) {

	private val dao = database.mediathekShowDao()

	private val profileId: String
		get() = activeProfile.id.value

	/** Running, paused, failed and finished ones, the newest first. */
	fun getDownloads(): Flow<List<PersistedMediathekShow>> = ofProfile(dao::getDownloads)

	/** Started, but not finished. */
	fun getShowsToContinue(): Flow<List<PersistedMediathekShow>> {
		return getStartedShows().map { shows -> shows.filter { !it.isFinished } }
	}

	fun getStartedShows(): Flow<List<PersistedMediathekShow>> = ofProfile(dao::getStartedShows)

	/** @param seriesId see [MediathekShow.seriesId] */
	fun getLastWatchedEpisode(seriesId: String): Flow<PersistedMediathekShow?> {
		return ofProfile { dao.getLastWatchedEpisode(seriesId, it) }
	}

	fun persistOrUpdateShow(show: MediathekShow): Flow<PersistedMediathekShow> {
		return ofProfile { profileId ->
			dao.getFromApiId(show.apiId, profileId).onStart { dao.insertOrUpdate(show, profileId) }
		}.filterNotNull()
	}

	fun getPersistedShow(id: Int): Flow<PersistedMediathekShow> = ofProfile { dao.getFromId(id, it) }

	fun getPersistedShowByApiId(apiId: String): Flow<PersistedMediathekShow?> {
		return ofProfile { dao.getFromApiId(apiId, it) }
	}

	fun getPersistedShowByDownloadId(downloadId: Int): Flow<PersistedMediathekShow?> {
		return ofProfile { dao.getFromDownloadId(downloadId, it) }
	}

	suspend fun saveDownload(download: DownloadRecord) = dao.saveDownload(download)

	suspend fun updateDownloadState(
		downloadId: Int,
		status: DownloadStatus,
		progress: Int,
		size: Long,
		error: DownloadError?
	) {
		dao.updateDownloadState(downloadId, status, progress, size, error)
	}

	suspend fun forgetDownloadPath(downloadId: Int) = dao.forgetDownloadPath(downloadId)

	/** Shows the download in the list of the profile, another one can have loaded it. */
	suspend fun addDownload(showId: Int) = dao.setHasDownload(showId, true, profileId)

	/** @return false if another profile still needs the file */
	suspend fun removeDownload(showId: Int, profileId: String = this.profileId): Boolean {
		dao.setHasDownload(showId, false, profileId)
		return !dao.isDownloadUsed(showId)
	}

	/** @return false if no profile has it, for example because it has just been deleted */
	suspend fun isDownloadUsed(showId: Int): Boolean = dao.isDownloadUsed(showId)

	suspend fun getMissingBytesOfOthers(showId: Int): Long = dao.getMissingBytesOfOthers(showId)

	suspend fun removeDownloadForAll(showId: Int) = dao.removeDownloadForAll(showId)

	/** @return ids of the shows a profile has loaded */
	suspend fun getDownloadIds(profileId: String): List<Int> = dao.getDownloadIds(profileId)

	/** @return profile to open for a download, the active one if it has loaded it too */
	suspend fun getDownloadOwner(showId: Int): String {
		val owners = dao.getDownloadOwners(showId)
		return if (owners.isEmpty() || profileId in owners) profileId else owners.first()
	}

	/** @return ids of the shows, of all profiles */
	suspend fun getUnfinishedDownloads(): List<Int> = dao.getUnfinishedDownloads()

	/** @return ids of the complete downloads and those whose file is missing, of all profiles */
	suspend fun getFinishedDownloads(): List<Int> = dao.getFinishedDownloads()

	/** @param profileId who has watched it, the player can end after another profile was chosen */
	suspend fun setPlaybackPosition(
		showId: Int,
		positionMillis: Long,
		durationMillis: Long,
		profileId: String = this.profileId
	) {
		dao.setPlaybackPosition(showId, positionMillis, durationMillis, DateTime.now(), profileId)
	}

	/**
	 * The progress belongs to the video, whoever plays it: the latest one of these moves to the show
	 * that plays now, the others leave "continue watching".
	 *
	 * @param apiIds of the same video at several broadcasters
	 */
	suspend fun takeOverProgress(apiIds: List<String>, toShowId: Int) {
		val last = lastPlayed(apiIds, getStartedShows().first()) ?: return
		val playingApiId = getPersistedShow(toShowId).first().mediathekShow.apiId

		if (last.id != toShowId) {
			setPlaybackPosition(toShowId, last.playbackPosition, last.videoDuration)
		}
		apiIds.filter { it != playingApiId }.forEach { resetPlaybackPosition(it) }
	}

	/**
	 * By hand, also for episodes that were never played.
	 *
	 * @param seriesTitle of the episodes
	 * @param items in the order of the list, the last one counts as watched last
	 */
	suspend fun markWatched(items: List<CatalogItem>, seriesTitle: String, now: DateTime = DateTime.now()) {
		items.forEachIndexed { index, item ->
			dao.insertIfUnknown(item.toShow(seriesTitle), profileId)
			dao.markAsPlayed(item.libraryId, now.plus(index.toLong()), profileId)
		}
	}

	suspend fun markAsPlayed(apiId: String) = dao.markAsPlayed(apiId, DateTime.now(), profileId)

	suspend fun resetPlaybackPosition(apiId: String) = dao.resetPlaybackPosition(apiId, profileId)

	suspend fun resetAllPlaybackPositions() = dao.resetAllPlaybackPositions(profileId)

	/** Starts again with the data of the new profile when it changes. */
	@OptIn(ExperimentalCoroutinesApi::class)
	private fun <T> ofProfile(query: (profileId: String) -> Flow<T>): Flow<T> {
		return activeProfile.id
			.flatMapLatest { query(it) }
			.distinctUntilChanged()
			.flowOn(Dispatchers.IO)
	}
}

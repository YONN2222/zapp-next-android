package com.yonn2222.zapp.data.library

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import com.yonn2222.zapp.download.DownloadError
import kotlinx.coroutines.flow.Flow
import org.joda.time.DateTime

/** Every show, with what the profile has done with it. Other profiles are never part of the result. */
private const val SHOWS_OF_PROFILE = "SELECT show.*, " +
	"COALESCE(own.playbackPosition, 0) AS playbackPosition, " +
	"COALESCE(own.videoDuration, 0) AS videoDuration " +
	"FROM PersistedMediathekShow AS show " +
	"LEFT JOIN ProfileShow AS own ON own.showId = show.id AND own.profileId = :profileId "

private const val ROW_OF_PROFILE = "WHERE profileId = :profileId " +
	"AND showId = (SELECT id FROM PersistedMediathekShow WHERE apiId = :apiId)"

@Dao
interface MediathekShowDao {

	@Query("$SHOWS_OF_PROFILE WHERE own.playbackPosition > 0 ORDER BY own.lastPlayedBackAt DESC")
	fun getStartedShows(profileId: String): Flow<List<PersistedMediathekShow>>

	@Query("$SHOWS_OF_PROFILE WHERE own.hasDownload AND show.downloadStatus IN (1,2,3,4,6,9,10,11,12,13) ORDER BY show.downloadedAt DESC")
	fun getDownloads(profileId: String): Flow<List<PersistedMediathekShow>>

	@Query(
		"$SHOWS_OF_PROFILE WHERE show.seriesId = :seriesId AND own.playbackPosition > 0 " +
			"ORDER BY own.lastPlayedBackAt DESC LIMIT 1"
	)
	fun getLastWatchedEpisode(seriesId: String, profileId: String): Flow<PersistedMediathekShow?>

	@Query("$SHOWS_OF_PROFILE WHERE show.id = :id")
	fun getFromId(id: Int, profileId: String): Flow<PersistedMediathekShow>

	@Query("$SHOWS_OF_PROFILE WHERE show.apiId = :apiId")
	fun getFromApiId(apiId: String, profileId: String): Flow<PersistedMediathekShow?>

	@Query("$SHOWS_OF_PROFILE WHERE show.downloadId = :downloadId")
	fun getFromDownloadId(downloadId: Int, profileId: String): Flow<PersistedMediathekShow?>

	@Query("SELECT * FROM PersistedMediathekShow WHERE apiId = :apiId")
	suspend fun getStoredShow(apiId: String): StoredShow?

	/** @return its new id */
	@Insert
	suspend fun insert(show: StoredShow): Long

	@Update
	suspend fun update(show: StoredShow)

	@Insert(onConflict = OnConflictStrategy.IGNORE)
	suspend fun insertIfMissing(show: ProfileShow)

	@Query(
		"UPDATE ProfileShow SET videoDuration = :durationMillis " +
			"WHERE profileId = :profileId AND showId = :showId AND videoDuration = 0"
	)
	suspend fun setDurationIfUnknown(showId: Int, durationMillis: Long, profileId: String)

	@Transaction
	suspend fun insertOrUpdate(show: MediathekShow, profileId: String) {
		val storedShow = getStoredShow(show.apiId)
		val showId = storedShow?.id ?: insert(StoredShow(mediathekShow = show)).toInt()

		if (storedShow != null) {
			update(storedShow.updatedWith(show))
		}

		insertIfMissing(ProfileShow(profileId, showId))
		setDurationIfUnknown(showId, (show.duration?.toLongOrNull() ?: 0) * 1000, profileId)
	}

	/** Unlike [insertOrUpdate] it never replaces what is already known about the show. */
	@Transaction
	suspend fun insertIfUnknown(show: MediathekShow, profileId: String) {
		val showId = getStoredShow(show.apiId)?.id ?: insert(StoredShow(mediathekShow = show)).toInt()

		insertIfMissing(ProfileShow(profileId, showId))
		setDurationIfUnknown(showId, (show.duration?.toLongOrNull() ?: 0) * 1000, profileId)
	}

	@Update(entity = StoredShow::class)
	suspend fun saveDownload(download: DownloadRecord)

	@Query("UPDATE ProfileShow SET hasDownload = :hasDownload WHERE profileId = :profileId AND showId = :showId")
	suspend fun setHasDownload(showId: Int, hasDownload: Boolean, profileId: String)

	@Query("UPDATE ProfileShow SET hasDownload = 0 WHERE showId = :showId")
	suspend fun removeDownloadForAll(showId: Int)

	@Query("SELECT EXISTS (SELECT * FROM ProfileShow WHERE showId = :showId AND hasDownload)")
	suspend fun isDownloadUsed(showId: Int): Boolean

	@Query("SELECT showId FROM ProfileShow WHERE profileId = :profileId AND hasDownload")
	suspend fun getDownloadIds(profileId: String): List<Int>

	@Query("SELECT profileId FROM ProfileShow WHERE showId = :showId AND hasDownload")
	suspend fun getDownloadOwners(showId: Int): List<String>

	/** Also those that only belong to other profiles. */
	@Query("SELECT id FROM PersistedMediathekShow WHERE downloadStatus IN (1,2,3,6,9,10,11,12)")
	suspend fun getUnfinishedDownloads(): List<Int>

	/** Complete ones and those whose file is missing, of all profiles. */
	@Query("SELECT id FROM PersistedMediathekShow WHERE downloadStatus IN (4,13)")
	suspend fun getFinishedDownloads(): List<Int>

	/** What the running downloads still have to load, except for one of them. */
	@Query(
		"SELECT COALESCE(SUM(downloadSize - downloadSize * downloadProgress / 100), 0) " +
			"FROM PersistedMediathekShow WHERE downloadStatus = 2 AND id != :showId"
	)
	suspend fun getMissingBytesOfOthers(showId: Int): Long

	@Query("UPDATE PersistedMediathekShow SET downloadedVideoPath = NULL WHERE downloadId = :downloadId")
	suspend fun forgetDownloadPath(downloadId: Int)

	/** Changes nothing if the user has paused or deleted this download in the meantime. */
	@Query(
		"UPDATE PersistedMediathekShow SET downloadStatus=:status, downloadProgress=:progress, downloadSize=:size, " +
			"downloadError=:error WHERE downloadId=:downloadId AND " +
			"(downloadStatus!=:status OR downloadProgress!=:progress OR downloadSize!=:size)"
	)
	suspend fun updateDownloadState(
		downloadId: Int,
		status: DownloadStatus,
		progress: Int,
		size: Long,
		error: DownloadError?
	)

	@Query(
		"UPDATE ProfileShow SET playbackPosition = :positionMillis, videoDuration = :durationMillis, " +
			"lastPlayedBackAt = :lastPlayedBackAt WHERE profileId = :profileId AND showId = :showId"
	)
	suspend fun setPlaybackPosition(
		showId: Int,
		positionMillis: Long,
		durationMillis: Long,
		lastPlayedBackAt: DateTime,
		profileId: String
	)

	@Query("UPDATE ProfileShow SET playbackPosition = 0 $ROW_OF_PROFILE")
	suspend fun resetPlaybackPosition(apiId: String, profileId: String)

	/** Also works if the length is unknown. */
	@Query(
		"UPDATE ProfileShow SET playbackPosition = MAX(videoDuration, 1), videoDuration = MAX(videoDuration, 1), " +
			"lastPlayedBackAt = :playedAt $ROW_OF_PROFILE"
	)
	suspend fun markAsPlayed(apiId: String, playedAt: DateTime, profileId: String)

	@Query("UPDATE ProfileShow SET playbackPosition = 0 WHERE profileId = :profileId")
	suspend fun resetAllPlaybackPositions(profileId: String)
}

package com.yonn2222.zapp.data.backup

import com.yonn2222.zapp.data.collections.CollectionShow
import com.yonn2222.zapp.data.collections.ShowCollection
import com.yonn2222.zapp.data.history.HistoryEntry
import com.yonn2222.zapp.data.library.MediathekShowDao
import com.yonn2222.zapp.data.library.ProfileShow
import com.yonn2222.zapp.data.library.StoredShow
import org.joda.time.DateTime

// Rows of the database as entries of the backup, which are also those of the synced file.

fun StartedShow.toBackup() = BackupProgress(
	show = show,
	position = playbackPosition / 1000.0,
	duration = videoDuration / 1000.0,
	playedAt = lastPlayedBackAt ?: DateTime(0)
)

fun HistoryEntry.toBackup(): HistoryEntry = copy(id = capitalId(id))

fun ShowCollection.toBackup(shows: List<CollectionShow>) = BackupCollection(
	id = capitalId(id),
	name = name,
	createdAt = createdAt,
	sortOrder = sortOrder,
	shows = shows.map { BackupTitle(it.item, it.show, it.addedAt) }
)

suspend fun MediathekShowDao.storeProgress(progress: BackupProgress, profileId: String) {
	// other profiles and downloads use the same row, so a known one stays as it is
	val showId = getStoredShow(progress.show.apiId)?.id ?: insert(StoredShow(mediathekShow = progress.show)).toInt()

	insertIfMissing(ProfileShow(profileId, showId))
	setPlaybackPosition(
		showId = showId,
		positionMillis = (progress.position * 1000).toLong(),
		durationMillis = (progress.duration * 1000).toLong(),
		lastPlayedBackAt = progress.playedAt,
		profileId = profileId
	)
}

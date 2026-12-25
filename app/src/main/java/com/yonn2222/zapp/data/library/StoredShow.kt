package com.yonn2222.zapp.data.library

import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import com.yonn2222.zapp.download.DownloadError
import org.joda.time.DateTime

/**
 * Video one of the profiles has used in any way, with its download. All profiles share this row,
 * what each of them has done with it is in [ProfileShow].
 */
@Entity(tableName = "PersistedMediathekShow", indices = [Index(value = ["apiId"], unique = true)])
data class StoredShow(

	@PrimaryKey(autoGenerate = true)
	val id: Int = 0,

	val createdAt: DateTime = DateTime.now(),
	val showUpdatedAt: DateTime? = DateTime.now(),

	// see DownloadRecord
	val downloadId: Int = 0,
	val downloadedAt: DateTime? = null,
	val downloadedVideoPath: String? = null,
	val downloadStatus: DownloadStatus = DownloadStatus.NONE,
	val downloadProgress: Int = 0,
	val downloadKind: DownloadKind = DownloadKind.File,
	val downloadQuality: Quality? = null,
	val downloadSize: Long = 0,
	val downloadError: DownloadError? = null,

	@Embedded
	val mediathekShow: MediathekShow
) {

	fun updatedWith(show: MediathekShow): StoredShow {
		// a home row does not know the series of an episode, its page does
		val isSeriesUnknown = show.seriesId == null

		return copy(
			showUpdatedAt = DateTime.now(),
			mediathekShow = show.copy(
				seriesId = if (isSeriesUnknown) mediathekShow.seriesId else show.seriesId,
				seasonTitle = if (isSeriesUnknown) mediathekShow.seasonTitle else show.seasonTitle,
				episodeNumber = if (isSeriesUnknown) mediathekShow.episodeNumber else show.episodeNumber,
				genre = show.genre ?: mediathekShow.genre,
				availableUntil = show.availableUntil ?: mediathekShow.availableUntil,
				minimumAge = show.minimumAge ?: mediathekShow.minimumAge
			)
		)
	}
}

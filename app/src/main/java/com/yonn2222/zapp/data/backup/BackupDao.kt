package com.yonn2222.zapp.data.backup

import androidx.room.Dao
import androidx.room.Embedded
import androidx.room.Query
import com.yonn2222.zapp.data.library.MediathekShow
import org.joda.time.DateTime

data class StartedShow(
	@Embedded
	val show: MediathekShow,
	val playbackPosition: Long,
	val videoDuration: Long,
	val lastPlayedBackAt: DateTime?
)

@Dao
interface BackupDao {

	/** The last played one first. */
	@Query(
		"SELECT show.*, own.playbackPosition, own.videoDuration, own.lastPlayedBackAt " +
			"FROM ProfileShow AS own INNER JOIN PersistedMediathekShow AS show ON show.id = own.showId " +
			"WHERE own.profileId = :profileId AND own.playbackPosition > 0 ORDER BY own.lastPlayedBackAt DESC"
	)
	suspend fun getStartedShows(profileId: String): List<StartedShow>
}

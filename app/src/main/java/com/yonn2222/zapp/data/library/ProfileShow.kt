package com.yonn2222.zapp.data.library

import androidx.room.Entity
import androidx.room.Index
import org.joda.time.DateTime

/** What one profile has done with a [StoredShow]. */
@Entity(primaryKeys = ["profileId", "showId"], indices = [Index("showId")])
data class ProfileShow(
	val profileId: String,
	val showId: Int,
	val lastPlayedBackAt: DateTime? = null,
	val playbackPosition: Long = 0,
	val videoDuration: Long = 0,

	/** The file is there only once, but every profile only sees what it has loaded itself. */
	val hasDownload: Boolean = false
)

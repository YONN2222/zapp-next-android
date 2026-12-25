package com.yonn2222.zapp.data.history

import androidx.annotation.Keep
import androidx.room.Embedded
import androidx.room.Entity
import com.yonn2222.zapp.data.catalog.ChannelTable
import com.yonn2222.zapp.data.library.MediathekShow
import com.yonn2222.zapp.data.library.toCatalogItem
import java.util.UUID
import org.joda.time.DateTime
import org.joda.time.LocalDate

/** One playing of a show. The names are also those in the backup file, so they must never change. */
@Keep
data class HistoryEntry(
	val id: String,

	/** Id in the library. Shows of the classic search have no broadcaster in front. */
	val showId: String,
	val title: String,
	val channel: String,

	// null if the show belongs to no series
	val seriesId: String? = null,
	val seriesTitle: String? = null,

	/** Key of a group in "row-groups.json", if it is known. */
	val genre: String? = null,
	val imageUrl: String? = null,
	val detailsUrl: String? = null,

	/** Only for shows of the classic search, all others are asked for a new address. */
	val videoUrl: String? = null,

	val start: DateTime,
	val end: DateTime,

	/** Time the show was really running, without pauses and jumps. */
	val playedSeconds: Double = 0.0,

	/** Of the whole show, in seconds. */
	val length: Double = 0.0,

	/** How far the viewer got, between 0 and 1. */
	val share: Double = 0.0
) {
	/** Same limit as for the progress in the library. */
	val isFinished: Boolean
		get() = share >= 0.95

	val day: LocalDate
		get() = start.toLocalDate()

	fun withChannelName(table: ChannelTable) = copy(channel = table.nameOf(channel))

	/** To open or play it again. */
	val show: MediathekShow
		get() = MediathekShow(
			apiId = showId,
			topic = seriesTitle.orEmpty(),
			title = title,
			channel = channel,
			duration = length.toInt().toString(),
			videoUrl = videoUrl.orEmpty(),
			imageUrl = imageUrl,
			detailsUrl = detailsUrl,
			seriesId = seriesId,
			genre = genre
		)

	companion object {

		fun create(show: MediathekShow, now: DateTime): HistoryEntry {
			val isFromCatalog = show.toCatalogItem() != null
			// the classic search has no series, but the topic of an episode is the name of its series
			val belongsToSeries = show.topic != show.title && (show.seriesId != null || !isFromCatalog)

			return HistoryEntry(
				id = UUID.randomUUID().toString(),
				showId = show.apiId,
				title = show.title,
				channel = show.channel,
				seriesId = show.seriesId,
				seriesTitle = show.topic.takeIf { belongsToSeries && it.isNotEmpty() },
				genre = show.genre,
				imageUrl = show.imageUrl,
				detailsUrl = show.detailsUrl,
				videoUrl = show.videoUrl.takeIf { !isFromCatalog },
				start = now,
				end = now
			)
		}
	}
}

/** For the page "Verlauf": every video once a day, with its last time. Expects the last entry first. */
fun historyDays(entries: List<HistoryEntry>): Map<LocalDate, List<HistoryEntry>> {
	return entries.distinctBy { it.showId to it.day }.groupBy { it.day }
}

/** A [HistoryEntry] and whose it is. */
@Entity(tableName = "History", primaryKeys = ["profileId", "id"])
data class HistoryRecord(
	val profileId: String,

	@Embedded
	val entry: HistoryEntry
)

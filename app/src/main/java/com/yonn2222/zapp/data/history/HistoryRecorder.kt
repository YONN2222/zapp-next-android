package com.yonn2222.zapp.data.history

import com.yonn2222.zapp.data.library.MediathekShow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import org.joda.time.DateTime
import org.joda.time.Duration

/** Whoever only takes a look at a video has not watched it. */
private const val MINIMUM_SECONDS = 30

private const val SECONDS_BETWEEN_SAVES = 10

/** Reports that are further apart were interrupted by a pause. */
private const val LONGEST_STEP_SECONDS = 2.0

/** Going on with the same show within this time is still the same playing. */
private val LONGEST_BREAK = Duration.standardMinutes(30)

/** Measures how long the videos of one player really run and writes that into the history. */
class HistoryRecorder(private val dao: HistoryDao) {

	// the calls wait for each other, so an older state never replaces a newer one
	private val mutex = Mutex()

	private var running: HistoryRecord? = null
	private var isStored = false
	private var storedSeconds = 0.0
	private var lastReport: DateTime? = null

	/** Call this at least every two seconds while the picture moves. */
	suspend fun playing(
		show: MediathekShow,
		profileId: String,
		positionMillis: Long,
		durationMillis: Long,
		now: DateTime = DateTime.now()
	) = mutex.withLock {
		val record = running?.takeIf { it.goesOnWith(show, profileId, now) } ?: startRecord(show, profileId, now)
		val step = lastReport?.let { (now.millis - it.millis) / 1000.0 } ?: 0.0
		val entry = record.entry.copy(
			end = now,
			playedSeconds = record.entry.playedSeconds + if (step in 0.0..LONGEST_STEP_SECONDS) step else 0.0,
			length = durationMillis / 1000.0,
			share = maxOf(record.entry.share, positionMillis.toDouble() / durationMillis).coerceAtMost(1.0)
		)

		running = record.copy(entry = entry)
		lastReport = now

		if (entry.playedSeconds - storedSeconds >= SECONDS_BETWEEN_SAVES) {
			store()
		}
	}

	/** Call this whenever the video stops. */
	suspend fun save() = mutex.withLock { store() }

	/** Goes on with the last entry of the history if it is still the same playing. */
	private suspend fun startRecord(show: MediathekShow, profileId: String, now: DateTime): HistoryRecord {
		store()

		val last = dao.getLast(profileId)?.takeIf { it.goesOnWith(show, profileId, now) }
		val record = last ?: HistoryRecord(profileId, HistoryEntry.create(show, now))
		isStored = last != null
		storedSeconds = record.entry.playedSeconds
		lastReport = null

		return record
	}

	private suspend fun store() {
		val record = running ?: return

		if (record.entry.playedSeconds < MINIMUM_SECONDS) {
			return
		}

		if (!isStored) {
			dao.add(listOf(record))
			isStored = true
		} else if (dao.update(record) == 0) {
			// the user has removed it, what is still playing becomes a new entry
			running = null
		}
		storedSeconds = record.entry.playedSeconds
	}

	private fun HistoryRecord.goesOnWith(show: MediathekShow, profileId: String, now: DateTime): Boolean {
		return this.profileId == profileId && entry.showId == show.apiId && !now.isAfter(entry.end.plus(LONGEST_BREAK))
	}
}

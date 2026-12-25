package com.yonn2222.zapp.player

import androidx.media3.common.C
import androidx.media3.common.Player
import com.yonn2222.zapp.data.history.HistoryRecorder
import com.yonn2222.zapp.data.library.MediathekRepository
import com.yonn2222.zapp.data.library.MediathekShow
import com.yonn2222.zapp.data.profiles.ActiveProfile
import com.yonn2222.zapp.data.settings.AppSettings
import java.util.*
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.last
import kotlinx.coroutines.launch
import org.joda.time.DateTime

/** Stores how far the profile has watched the current video, in the library and in the history. */
class WatchedProgress(
	/** Changes when the video moves to another device. */
	private val output: StateFlow<Player>,
	/** Ends later than the player, so the last position is stored too. */
	private val applicationScope: CoroutineScope,
	private val settings: AppSettings,
	private val activeProfile: ActiveProfile,
	private val historyRecorder: HistoryRecorder,
	private val mediathekRepository: MediathekRepository
) {

	private val player get() = output.value

	/** What the current video is in the library, null for live streams and until it is loaded. */
	var show: MediathekShow? = null
		private set

	/** Id of the current video in the library, 0 if it is not there. */
	private var showId = 0

	/** Who is watching, the profile of the app can change before the player ends. */
	private var profileId = activeProfile.id.value

	/**
	 * A finished video starts from the beginning. It stays finished in the library until it has really
	 * been played again, otherwise a series would forget how far the user is.
	 */
	private var isPlayedAgain = false

	/** @param showId 0 if the video is not in the library */
	fun start(showId: Int) {
		this.showId = showId
		profileId = activeProfile.id.value
		show = null
	}

	suspend fun findStartPosition(): Long {
		if (showId == 0) {
			return 0
		}

		val stored = mediathekRepository.getPersistedShow(showId).first()
		show = stored.mediathekShow
		isPlayedAgain = stored.isFinished
		return if (stored.isFinished) 0 else stored.playbackPosition
	}

	fun save() {
		val position = player.currentPosition
		val duration = player.duration

		if (showId == 0 || duration == C.TIME_UNSET || (isPlayedAgain && position == 0L)) {
			return
		}

		isPlayedAgain = false
		val showId = showId
		val profileId = profileId
		applicationScope.launch { mediathekRepository.setPlaybackPosition(showId, position, duration, profileId) }
	}

	fun reportToHistory() {
		val show = show
		val position = player.currentPosition
		val duration = player.duration

		if (show == null || duration <= 0 || !settings.remembersHistory.value.value) {
			return
		}

		val profileId = profileId
		val now = DateTime.now()
		applicationScope.launch { historyRecorder.playing(show, profileId, position, duration, now) }
	}

	fun saveHistory() {
		applicationScope.launch { historyRecorder.save() }
	}

	/** Moves on to another broadcaster of the same video, @return its id in the library or null if there is none */
	suspend fun moveTo(findOther: suspend (apiId: String) -> Int?): Int? {
		val apiId = show?.apiId ?: return null
		val position = player.currentPosition
		val duration = player.duration

		// stored before the progress moves to the other broadcaster
		if (duration != C.TIME_UNSET && position > 0) {
			mediathekRepository.setPlaybackPosition(showId, position, duration, profileId)
		}
		val otherId = findOther(apiId)
		// the failed video must not get its position back
		if (otherId != null) showId = 0

		return otherId
	}
}

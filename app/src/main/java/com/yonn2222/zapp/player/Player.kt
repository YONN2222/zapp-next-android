package com.yonn2222.zapp.player

import android.content.Context
import androidx.media3.common.C
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player.Listener
import androidx.media3.common.Player.STATE_ENDED
import androidx.media3.datasource.cache.Cache
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.trackselection.DefaultTrackSelector
import androidx.media3.session.MediaSession
import com.yonn2222.zapp.R
import com.yonn2222.zapp.data.catalog.VideoPreparer
import com.yonn2222.zapp.data.catalog.united.UnitedCatalog
import com.yonn2222.zapp.data.history.HistoryRecorder
import com.yonn2222.zapp.data.library.MediathekRepository
import com.yonn2222.zapp.data.profiles.ActiveProfile
import com.yonn2222.zapp.data.network.NetworkReturns
import com.yonn2222.zapp.data.settings.AppSettings
import com.yonn2222.zapp.data.settings.StreamQualityBucket
import com.yonn2222.zapp.player.versions.VideoVersion
import com.yonn2222.zapp.player.versions.VideoVersionRepository
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.merge
import kotlinx.coroutines.launch
import okhttp3.OkHttpClient
import timber.log.Timber

/** Plays one video at a time and remembers its position. Only used on the main thread. */
class Player(
	private val context: Context,
	applicationScope: CoroutineScope,
	httpClient: OkHttpClient,
	streamCache: Cache,
	private val settings: AppSettings,
	activeProfile: ActiveProfile,
	historyRecorder: HistoryRecorder,
	private val mediathekRepository: MediathekRepository,
	versionRepository: VideoVersionRepository,
	unitedCatalog: UnitedCatalog,
	private val videoPreparer: VideoPreparer,
	private val chosenLanguages: ChosenLanguages,
	networkReturns: NetworkReturns,

	/** Null if this build or this device can not cast. */
	val casting: Casting?
) : Listener {

	private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
	private val mobileDataWatcher = MobileDataWatcher(context, onChange = ::loadVideo)
	private val allowedQuality = AllowedQuality(settings, mobileDataWatcher)
	private val trackSelector = DefaultTrackSelector(context).apply {
		setParameters(buildUponParameters().setIgnoredTextSelectionFlags(C.SELECTION_FLAG_DEFAULT))
	}

	private val exoPlayer: ExoPlayer = createExoPlayer(
		context,
		httpClient,
		streamCache,
		trackSelector,
		mobileDataWatcher::isOnMobileData
	)
	val mediaSession: MediaSession = MediaSession.Builder(context, exoPlayer).build()
	private val device = PlayerOutput(exoPlayer, mediaSession)
	val output: StateFlow<androidx.media3.common.Player> = device.player
	val isCasting: Boolean
		get() = device.isCasting

	val languages = PlayerLanguages(context, output, settings, versionRepository, chosenLanguages, scope, ::playVersion)
	private val progress = WatchedProgress(
		output, applicationScope, settings, activeProfile, historyRecorder, mediathekRepository
	)
	val nextEpisodes = NextEpisodes(
		context, unitedCatalog, mediathekRepository, videoPreparer, settings, scope, ::load
	)
	val sleepTimer = SleepTimer(scope) {
		output.value.pause()
		nextEpisodes.cancel()
	}

	private val _currentVideo = MutableStateFlow<VideoInfo?>(null)
	val currentVideo: StateFlow<VideoInfo?> = _currentVideo

	private val _error = MutableStateFlow<PlayerError?>(null)
	val error: StateFlow<PlayerError?> = _error

	private val _asksForMobileData = MutableStateFlow(false)

	/** True while the video waits for the consent of the user to load it over mobile data. */
	val asksForMobileData: StateFlow<Boolean> = _asksForMobileData

	/** Video as it has been passed to [load], while [currentVideo] reflects the selected version. */
	private var requestedVideo: VideoInfo? = null

	private var loadJob: Job? = null
	private val playableUrls = PlayableUrls()

	/** Videos that did not play, another broadcaster of the same one is tried instead. */
	private val failedApiIds = mutableSetOf<String>()

	/** Null until the video was loaded for the first time. */
	private var lastPosition: Long? = null

	private val loadTime = LoadTime()

	init {
		scope.launch { output.listen(this@Player) }
		casting?.let { casting ->
			scope.launch { casting.session.drop(1).collect { moveTo(it) } }
			scope.launch { casting.results.collect { onCastResult(it) } }
		}
		scope.launch {
			merge(settings.mobileQuality.value, settings.wifiQuality.value).collect { loadVideo() }
		}
		scope.launch {
			networkReturns.count.drop(1).collect {
				// a video the viewer has paused stays paused
				if (_error.value?.isConnectionLost == true && output.value.playWhenReady) retry()
			}
		}
		scope.launch {
			settings.skipSeconds.value.collect { seconds ->
				exoPlayer.setSeekBackIncrementMs(seconds * 1000L)
				exoPlayer.setSeekForwardIncrementMs(seconds * 1000L)
			}
		}
		scope.launch {
			while (true) {
				delay(1.seconds)
				val player = output.value
				if (player.isPlaying) {
					rememberPosition()
					progress.save()
					progress.reportToHistory()
					nextEpisodes.onPositionChanged(remainingMillis = player.duration - player.currentPosition)
				}
			}
		}
	}

	/** Does nothing if this video is already there, for example when the user returns to the player. */
	fun load(video: VideoInfo) {
		if (video == requestedVideo) {
			return
		}

		progress.save()
		device.clear()

		requestedVideo = video
		progress.start(video.id)
		_currentVideo.value = video
		lastPosition = null
		allowedQuality.mayUseMobileDataOnce = false
		languages.reset(video)
		nextEpisodes.reset()
		loadTime.start()
		loadVideo()
	}

	/** Ends the video and forgets it, so nothing of it reaches the next profile. */
	fun close() {
		progress.save()
		progress.saveHistory()
		loadJob?.cancel()
		device.clear()
		casting?.disconnect()
		sleepTimer.stop()
		chosenLanguages.clear()
		requestedVideo = null
		progress.start(showId = 0)
		_currentVideo.value = null
		_error.value = null
		_asksForMobileData.value = false
		nextEpisodes.reset()
	}

	/** Tries it again after an error. */
	fun retry() {
		rememberPosition()
		// the viewer wants to try again, so every broadcaster gets another chance
		failedApiIds.clear()
		// without this the unchanged url would not be loaded again
		device.clear()
		loadVideo()
	}

	fun useMobileDataOnce() {
		allowedQuality.mayUseMobileDataOnce = true
		loadVideo()
	}

	fun destroy() {
		progress.save()
		progress.saveHistory()
		scope.cancel()
		casting?.release()
		mobileDataWatcher.stop()
		mediaSession.release()
		exoPlayer.release()
	}

	override fun onPlaybackStateChanged(playbackState: Int) {
		if (playbackState == STATE_ENDED) {
			progress.save()
			nextEpisodes.onVideoEnded()
		}
	}

	override fun onRenderedFirstFrame() = loadTime.onFirstPicture()

	override fun onIsPlayingChanged(isPlaying: Boolean) {
		if (isPlaying) {
			requestedVideo?.let(nextEpisodes::search)
		} else {
			progress.saveHistory()
		}
	}

	override fun onPlayerError(error: PlaybackException) {
		Timber.e(error, "player error %s", error.errorCodeName)

		when {
			// after a long pause the live stream has moved on
			error.errorCode == PlaybackException.ERROR_CODE_BEHIND_LIVE_WINDOW -> retry()
			error.isDecodingError && playOtherFile() -> Unit
			else -> _currentVideo.value?.let { playElsewhere(playerError(error, it)) }
		}
	}

	/** Goes on at the same place on another device, or on this one after casting. */
	private fun moveTo(session: CastSession?) {
		progress.save()
		rememberPosition()
		device.moveTo(session)
		loadVideo()
	}

	private fun onCastResult(result: CastResult) {
		when {
			result == CastResult.Failed -> if (!playOtherFile()) playElsewhere(PlayerError(R.string.error_stream_unknown))
			nextEpisodes.startsByItself -> nextEpisodes.onVideoEnded()
			else -> casting?.disconnect()
		}
	}

	/** Goes on at another broadcaster, shows the error if there is none. */
	private fun playElsewhere(error: PlayerError) {
		loadJob?.cancel()
		loadJob = scope.launch {
			val showId = progress.moveTo { apiId ->
				failedApiIds.add(apiId)
				videoPreparer.prepareOther(apiId, failedApiIds)
			}

			if (showId == null) {
				_error.value = error
			} else {
				load(VideoInfo.fromShow(mediathekRepository.getPersistedShow(showId).first()))
			}
		}
	}

	private fun playVersion(version: VideoVersion) {
		_currentVideo.value = _currentVideo.value?.copy(
			url = version.url,
			urlLowestQuality = version.urlLowestQuality,
			urlHighestQuality = version.urlHighestQuality,
			subtitles = version.subtitles
		)
		loadVideo()
	}

	/** Loads the current video in the quality for the current network, if it is not already there. */
	private fun loadVideo() {
		val video = _currentVideo.value ?: return

		loadJob?.cancel()
		loadJob = scope.launch {
			val quality = allowedQuality.find(video, isCasting)
			_asksForMobileData.value = quality == null

			if (quality == null) {
				rememberPosition()
				device.clear()
			} else {
				prepareVideo(video, quality)
			}
		}
	}

	private suspend fun prepareVideo(video: VideoInfo, quality: StreamQualityBucket) {
		trackSelector.setStreamQuality(quality)
		// a television can not read the downloads of this device
		val source = if (isCasting) video.copy(filePath = null) else video
		val mediaItem = source.toMediaItem(context, playableUrls.find(source, quality))

		if (device.has(mediaItem)) {
			return
		}

		rememberPosition()
		val position = lastPosition ?: progress.findStartPosition()
		_error.value = null
		device.show(mediaItem, if (video.hasDuration) position else C.TIME_UNSET)
		loadTime.onPrepared()
	}

	private fun rememberPosition() {
		device.position?.let { lastPosition = it }
	}

	/** @return true if there is another file of the same video to continue with */
	private fun playOtherFile(): Boolean {
		val video = _currentVideo.value ?: return false
		val failedUrl = device.videoUri?.toString() ?: return false

		if (!playableUrls.reject(video, failedUrl)) {
			return false
		}

		loadVideo()
		return true
	}
}

package com.yonn2222.zapp.player

import android.content.Context
import coil3.SingletonImageLoader
import coil3.request.ImageRequest
import com.yonn2222.zapp.data.catalog.CatalogItem
import com.yonn2222.zapp.data.catalog.PlayableVideo
import com.yonn2222.zapp.data.catalog.VideoPreparer
import com.yonn2222.zapp.data.catalog.united.UnitedCatalog
import com.yonn2222.zapp.data.library.MediathekRepository
import com.yonn2222.zapp.data.settings.AppSettings
import com.yonn2222.zapp.player.ui.NEXT_CARD_PICTURE
import com.yonn2222.zapp.ui.components.sizeOfCard
import java.io.IOException
import kotlin.math.ceil
import kotlin.math.roundToInt
import kotlin.time.Duration.Companion.minutes
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import timber.log.Timber

private const val COUNTDOWN_SECONDS = 20
private val PREPARE_BEFORE_END = 1.minutes

/**
 * @param secondsLeft until the episode starts by itself, null before the last seconds of the video
 * @param error why the episode could not be started
 */
data class NextEpisodeState(val item: CatalogItem, val secondsLeft: Int? = null, val error: Exception? = null)

/** Finds the episode after the current one and starts it when that one has ended. */
class NextEpisodes(
	private val context: Context,
	private val unitedCatalog: UnitedCatalog,
	private val mediathekRepository: MediathekRepository,
	private val videoPreparer: VideoPreparer,
	private val settings: AppSettings,
	private val scope: CoroutineScope,
	private val play: (VideoInfo) -> Unit
) {

	private val _next = MutableStateFlow<NextEpisodeState?>(null)

	/** Null if there is none. */
	val next: StateFlow<NextEpisodeState?> = _next

	/** True if the next episode starts when the video has ended. */
	val startsByItself: Boolean
		get() = _next.value != null && !isCanceled && settings.playsNextEpisode.value.value

	private var findJob: Job? = null
	private var startJob: Job? = null
	private var preparedVideo: Deferred<PlayableVideo>? = null

	/** The user wants to see this video to its end. */
	private var isCanceled = false

	/** Call this whenever another video starts. */
	fun reset() {
		isCanceled = false
		findJob?.cancel()
		findJob = null
		startJob?.cancel()
		preparedVideo?.cancel()
		preparedVideo = null
		_next.value = null
	}

	/** Needs several requests, so call this only when the video already plays. Does nothing the second time. */
	fun search(video: VideoInfo) {
		if (findJob == null && video.id != 0) {
			findJob = scope.launch { find(video.id) }
		}
	}

	/** Loads the address and the picture ahead when the current video is almost over and counts down. */
	fun onPositionChanged(remainingMillis: Long) {
		if (isCanceled || !settings.playsNextEpisode.value.value) {
			return
		}

		if (remainingMillis in 0..PREPARE_BEFORE_END.inWholeMilliseconds) {
			_next.value?.let { prepare(it.item) }
		}

		val seconds = ceil(remainingMillis / 1000.0).toInt()
		_next.update { it?.copy(secondsLeft = seconds.takeIf { seconds in 0..COUNTDOWN_SECONDS }) }
	}

	fun onVideoEnded() {
		if (isCanceled || !settings.playsNextEpisode.value.value) {
			return
		}

		startJob?.cancel()
		startJob = scope.launch {
			findJob?.join()
			start()
		}
	}

	fun playNow() {
		startJob?.cancel()
		startJob = scope.launch { start() }
	}

	/** Nothing starts by itself after this video, but the user can still ask for the next one. */
	fun cancel() {
		isCanceled = true
		startJob?.cancel()
		_next.update { it?.copy(secondsLeft = null, error = null) }
	}

	private suspend fun find(showId: Int) {
		try {
			val show = mediathekRepository.getPersistedShow(showId).first().mediathekShow
			_next.value = unitedCatalog.findEpisodeAfter(show)?.let { NextEpisodeState(it) }
		} catch (e: IOException) {
			Timber.w(e, "next episode not found")
		}
	}

	private fun prepare(item: CatalogItem): Deferred<PlayableVideo> {
		preparedVideo?.let { return it }

		// in the width of the card, so it asks for the same address
		val width = (NEXT_CARD_PICTURE.value * context.resources.displayMetrics.density).roundToInt()
		val image = ImageRequest.Builder(context).data(item.landscapeImageUrl).sizeOfCard(width, width * 9 / 16).build()
		SingletonImageLoader.get(context).enqueue(image)

		return scope.async { videoPreparer.prepare(item) }.also { preparedVideo = it }
	}

	private suspend fun start() {
		val item = _next.value?.item ?: return

		try {
			val video = prepare(item).await() as PlayableVideo.Saved
			play(VideoInfo.fromShow(mediathekRepository.getPersistedShow(video.showId).first()))
		} catch (e: CancellationException) {
			throw e
		} catch (e: Exception) {
			Timber.w(e)
			preparedVideo = null
			_next.update { it?.copy(secondsLeft = null, error = e) }
		}
	}
}

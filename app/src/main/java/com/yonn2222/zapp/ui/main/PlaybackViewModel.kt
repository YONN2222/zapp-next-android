package com.yonn2222.zapp.ui.main

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.yonn2222.zapp.data.catalog.CatalogItem
import com.yonn2222.zapp.data.catalog.PlayableVideo
import com.yonn2222.zapp.data.catalog.VideoPreparer
import com.yonn2222.zapp.data.library.MediathekShow
import com.yonn2222.zapp.data.library.PersistedMediathekShow
import com.yonn2222.zapp.data.profiles.ActiveProfile
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch
import timber.log.Timber

/**
 * Starts videos from every screen.
 *
 * @param checkDownloads finds out which files of downloads have been deleted
 */
class PlaybackViewModel(
	private val videoPreparer: VideoPreparer,
	private val activeProfile: ActiveProfile,
	private val checkDownloads: suspend () -> Unit = {}
) : ViewModel() {

	private val _isLoading = MutableStateFlow(false)
	val isLoading: StateFlow<Boolean> = _isLoading

	private val _error = MutableStateFlow<Exception?>(null)
	val error: StateFlow<Exception?> = _error

	private val _readyVideos = Channel<PlayableVideo>(Channel.CONFLATED)

	/** Videos the player should open now. */
	val readyVideos = _readyVideos.receiveAsFlow()

	private var job: Job? = null
	private val leaveListener = ::cancel

	init {
		activeProfile.addLeaveListener(leaveListener)
	}

	override fun onCleared() = activeProfile.removeLeaveListener(leaveListener)

	fun play(item: CatalogItem) {
		prepare { videoPreparer.prepare(item, stopAtMissingFile = true) }
	}

	fun play(show: MediathekShow) {
		prepare { videoPreparer.prepare(show, stopAtMissingFile = true) }
	}

	fun resume(show: PersistedMediathekShow) = play(show.mediathekShow)

	/** The user has left the app or the profile, a video that gets ready now must not open the player later. */
	fun cancel() {
		job?.cancel()
		_isLoading.value = false
		_readyVideos.tryReceive()
	}

	fun dismissError() {
		_error.value = null
	}

	private fun prepare(getVideo: suspend () -> PlayableVideo) {
		job?.cancel()
		job = viewModelScope.launch {
			_error.value = null
			_isLoading.value = true

			try {
				checkDownloads()
				_readyVideos.send(getVideo())
			} catch (e: CancellationException) {
				throw e
			} catch (e: Exception) {
				Timber.w(e)
				_error.value = e
			}

			_isLoading.value = false
		}
	}
}

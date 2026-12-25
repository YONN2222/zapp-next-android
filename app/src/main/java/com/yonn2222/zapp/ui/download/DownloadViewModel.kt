package com.yonn2222.zapp.ui.download

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.yonn2222.zapp.BuildConfig
import com.yonn2222.zapp.R
import com.yonn2222.zapp.data.catalog.CatalogItem
import com.yonn2222.zapp.data.catalog.united.UnitedCatalog
import com.yonn2222.zapp.data.library.DownloadStatus
import com.yonn2222.zapp.data.library.MediathekRepository
import com.yonn2222.zapp.data.library.MediathekShow
import com.yonn2222.zapp.data.library.PersistedMediathekShow
import com.yonn2222.zapp.data.library.Quality
import com.yonn2222.zapp.download.DownloadController
import com.yonn2222.zapp.download.DownloadError
import com.yonn2222.zapp.download.DownloadFailedException
import com.yonn2222.zapp.ui.components.panel.ItemAction
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import timber.log.Timber

sealed interface DownloadPanel {

	/** @param show with the addresses that have just been loaded */
	data class ChooseQuality(val show: MediathekShow) : DownloadPanel

	/** @param libraryId of a show that is or was downloaded */
	data class Manage(val libraryId: String) : DownloadPanel

	data class ConfirmDelete(val libraryId: String) : DownloadPanel

	data class Failure(val error: Exception) : DownloadPanel
}

/**
 * Downloads for the buttons of every page.
 *
 * @param appScope what the user has started goes on when he leaves the page
 */
class DownloadViewModel(
	private val unitedCatalog: UnitedCatalog,
	private val library: MediathekRepository,
	private val downloadController: DownloadController,
	private val appScope: CoroutineScope
) : ViewModel() {

	/** By the id of the video in the library. */
	val downloads: StateFlow<Map<String, PersistedMediathekShow>> = library.getDownloads()
		.map { shows -> shows.associateBy { it.mediathekShow.apiId } }
		.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyMap())

	private val _panel = MutableStateFlow<DownloadPanel?>(null)
	val panel: StateFlow<DownloadPanel?> = _panel

	private val _loadingId = MutableStateFlow<String?>(null)

	/** Id of the video whose addresses are being loaded. */
	val loadingId: StateFlow<String?> = _loadingId

	/** Asks for the quality of a new download, otherwise shows what can be done with the existing one. */
	fun open(item: CatalogItem) {
		val downloadedId = unitedCatalog.offersOf(item).map { it.libraryId }.find { it in downloads.value }
		if (downloadedId != null) {
			manage(downloadedId)
			return
		}

		viewModelScope.launch {
			tryLoading(item.libraryId) {
				val show = unitedCatalog.loadForDownload(item)
				if (!show.hasAnyDownloadQuality()) {
					throw DownloadFailedException(DownloadError.Gone)
				}
				_panel.value = DownloadPanel.ChooseQuality(show)
			}
		}
	}

	/** For shows of the classic mode, their addresses are already known. */
	fun open(show: MediathekShow) {
		if (show.apiId in downloads.value) {
			manage(show.apiId)
		} else {
			_panel.value = DownloadPanel.ChooseQuality(show)
		}
	}

	fun manage(libraryId: String) {
		_panel.value = DownloadPanel.Manage(libraryId)
	}

	fun closePanel() {
		_panel.value = null
	}

	fun start(show: MediathekShow, quality: Quality) {
		appScope.launch {
			tryLoading(show.apiId) {
				downloadController.start(library.persistOrUpdateShow(show).first().id, quality)
			}
		}
	}

	fun delete(download: PersistedMediathekShow) {
		appScope.launch { downloadController.delete(download.id) }
	}

	/** Call when a page with downloads becomes visible. */
	fun refresh() {
		appScope.launch { downloadController.refresh() }
	}

	/** Everything that can be done with a download in its current state. */
	fun actions(download: PersistedMediathekShow): List<ItemAction> {
		val cancel = ItemAction(R.string.download_cancel, R.drawable.lucide_x) { delete(download) }

		val actions = when (download.downloadStatus) {
			DownloadStatus.COMPLETED -> listOf(
				ItemAction(R.string.download_delete, R.drawable.lucide_trash_2, isDestructive = true) {
					_panel.value = DownloadPanel.ConfirmDelete(download.mediathekShow.apiId)
				}
			)

			DownloadStatus.PAUSED -> listOf(
				ItemAction(R.string.download_resume, R.drawable.lucide_play) { resume(download) },
				cancel
			)

			DownloadStatus.FAILED -> listOf(
				ItemAction(R.string.try_again, R.drawable.lucide_rotate_cw) { resume(download) },
				cancel
			)

			DownloadStatus.FILE_MISSING -> listOf(
				ItemAction(R.string.download_again, R.drawable.lucide_rotate_cw) { resume(download) },
				ItemAction(R.string.download_remove, R.drawable.lucide_trash_2, isDestructive = true) { delete(download) }
			)

			else -> listOf(
				ItemAction(R.string.download_pause, R.drawable.lucide_pause) { pause(download) },
				cancel
			)
		}

		// a build without downloads can only remove what is there
		val loading = listOf(R.string.download_resume, R.string.try_again, R.string.download_again)
		return if (BuildConfig.DOWNLOADS_ENABLED) actions else actions.filterNot { it.text in loading }
	}

	private fun pause(download: PersistedMediathekShow) {
		appScope.launch { downloadController.pause(download.id) }
	}

	private fun resume(download: PersistedMediathekShow) {
		appScope.launch {
			tryLoading(download.mediathekShow.apiId) { downloadController.resume(download.id) }
		}
	}

	private suspend fun tryLoading(libraryId: String, action: suspend () -> Unit) {
		_loadingId.value = libraryId

		try {
			action()
		} catch (e: CancellationException) {
			throw e
		} catch (e: Exception) {
			Timber.w(e)
			_panel.value = DownloadPanel.Failure(e)
		} finally {
			_loadingId.value = null
		}
	}
}

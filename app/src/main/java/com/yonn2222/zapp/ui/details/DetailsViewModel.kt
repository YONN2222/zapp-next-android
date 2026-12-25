package com.yonn2222.zapp.ui.details

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.yonn2222.zapp.data.catalog.Broadcaster
import com.yonn2222.zapp.data.catalog.CatalogItem
import com.yonn2222.zapp.data.catalog.CatalogItemKind
import com.yonn2222.zapp.data.catalog.CatalogRepository
import com.yonn2222.zapp.data.catalog.united.UnitedCatalog
import com.yonn2222.zapp.data.library.MediathekRepository
import com.yonn2222.zapp.data.library.SavedItemRepository
import com.yonn2222.zapp.data.personal.SimilarShows
import com.yonn2222.zapp.ui.download.DownloadOffer
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import timber.log.Timber

class DetailsViewModel(
	private val item: CatalogItem,
	private val catalogRepository: CatalogRepository,
	private val mediathekRepository: MediathekRepository,
	private val savedItemRepository: SavedItemRepository,
	private val unitedCatalog: UnitedCatalog,
	similarShows: SimilarShows
) : ViewModel() {

	private val loadedState = MutableStateFlow(DetailsState(item))
	private var loadJob: Job? = null
	private var episodesJob: Job? = null

	private val seriesLoader =
		SeriesLoader(item, loadedState, catalogRepository, mediathekRepository, unitedCatalog)

	val state: StateFlow<DetailsState> = combine(
		loadedState,
		savedItemRepository.getSavedItems(),
		mediathekRepository.getStartedShows(),
		mediathekRepository.getDownloads()
	) { loaded, savedItems, startedShows, downloads ->
		loaded.copy(
			isSaved = savedItems.any { it.libraryId == item.libraryId },
			startedShows = startedShows.associateBy { it.mediathekShow.apiId },
			isDownloaded = downloads.any { it.downloadedFile != null && it.mediathekShow.apiId in loaded.offers.map(CatalogItem::libraryId) }
		)
	}.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), loadedState.value)

	init {
		load()
		viewModelScope.launch {
			val related = similarShows.find(item)
			loadedState.update { it.copy(related = related) }
		}
	}

	fun load() {
		loadJob?.cancel()
		loadJob = viewModelScope.launch {
			loadedState.update { it.copy(isLoading = true, error = null, downloadOffer = DownloadOffer.Loading) }

			try {
				if (item.kind == CatalogItemKind.Series) seriesLoader.load() else loadFilm()
			} catch (e: CancellationException) {
				throw e
			} catch (e: Exception) {
				Timber.w(e)
				loadedState.update { it.copy(isLoading = false, error = e, downloadOffer = DownloadOffer.None) }
			}
		}
	}

	fun toggleSaved() {
		viewModelScope.launch { savedItemRepository.toggle(item) }
	}

	fun markWatched(episodes: List<CatalogItem>) {
		viewModelScope.launch { mediathekRepository.markWatched(episodes, loadedState.value.item.title) }
	}

	/** Also forgets the position, at every broadcaster. */
	fun markUnwatched(libraryIds: List<String>) {
		viewModelScope.launch { libraryIds.forEach { mediathekRepository.resetPlaybackPosition(it) } }
	}

	fun chooseSource(broadcaster: Broadcaster) {
		unitedCatalog.choose(loadedState.value.item.title, broadcaster)
		if (item.kind == CatalogItemKind.Series) viewModelScope.launch { seriesLoader.loadAddressAhead() } else load()
	}

	fun showSeason(title: String) {
		seriesLoader.hasPickedSeason = true
		loadedState.update { it.copy(chosenSeasonTitle = title, haveEpisodesFailed = false) }
		episodesJob?.cancel()
		episodesJob = viewModelScope.launch { seriesLoader.loadFirstEpisodes() }
	}

	/** Loads the following part of the episodes, also again after it has failed. */
	fun loadMoreEpisodes() {
		val state = loadedState.value

		if (state.seasons.isNotEmpty() && !state.isLoadingEpisodes) {
			episodesJob = viewModelScope.launch { state.season?.let { seriesLoader.loadEpisodes(it) } }
		}
		if (item.kind == CatalogItemKind.Series && (state.nextEpisode == null || state.error != null)) {
			// it could not be found either
			load()
		}
	}

	/** Also tells whether the video is blocked, so the page can say so before playing. */
	private suspend fun loadFilm() {
		var failure: Exception? = null

		try {
			loadVideo()
		} catch (e: CancellationException) {
			throw e
		} catch (e: Exception) {
			Timber.w(e)
			failure = e
		}
		val ownOffer = if (failure == null) loadedState.value.downloadOffer else DownloadOffer.None
		// another broadcaster can still have something to store
		val offer = if (ownOffer == DownloadOffer.Refused) DownloadOffer.Loading else ownOffer
		loadedState.update { it.copy(isLoading = false, error = failure, downloadOffer = offer) }

		// an episode on its own has a title like "Folge 3", which many series use
		// the page is complete without them, another one can still play a blocked video
		val others = if (item.seriesId != null) emptyList() else unitedCatalog.findOffers(item).distinctBy { it.source }
		if (others.isEmpty()) {
			loadedState.update { it.copy(downloadOffer = ownOffer) }
			return
		}

		val offers = listOf(item) + others
		unitedCatalog.remember(offers, item.title)
		loadedState.update { it.copy(offers = offers) }
		loadVideo()
		loadedState.update { it.copy(error = null) }
	}

	private suspend fun loadVideo() {
		val shows = unitedCatalog.loadBestFirst(unitedCatalog.offersOf(item), catalogRepository::loadVideoAhead)
		val show = shows.first()

		loadedState.update {
			val detailedItem = it.item.copy(
				description = show.description ?: it.item.description,
				durationSeconds = it.item.durationSeconds ?: show.duration?.toIntOrNull()
			)
			it.copy(item = detailedItem).playing(shows)
		}
	}
}

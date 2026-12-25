package com.yonn2222.zapp.ui.details

import com.yonn2222.zapp.data.catalog.CatalogItem
import com.yonn2222.zapp.data.catalog.CatalogRepository
import com.yonn2222.zapp.data.catalog.SeriesDetails
import com.yonn2222.zapp.data.catalog.findNextEpisode
import com.yonn2222.zapp.data.catalog.isNumbered
import com.yonn2222.zapp.data.catalog.startedEpisode
import com.yonn2222.zapp.data.catalog.united.LoadedSeason
import com.yonn2222.zapp.data.catalog.united.SeriesOffer
import com.yonn2222.zapp.data.catalog.united.UnitedCatalog
import com.yonn2222.zapp.data.catalog.united.UnitedEpisode
import com.yonn2222.zapp.data.catalog.united.UnitedNextEpisode
import com.yonn2222.zapp.data.catalog.united.UnitedSeason
import com.yonn2222.zapp.data.catalog.united.findEpisode
import com.yonn2222.zapp.data.catalog.united.findNextEpisode
import com.yonn2222.zapp.data.catalog.united.uniteSeries
import com.yonn2222.zapp.data.library.MediathekRepository
import com.yonn2222.zapp.data.library.PersistedMediathekShow
import java.util.*
import com.yonn2222.zapp.ui.download.DownloadOffer
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.distinctUntilChangedBy
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.last
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import timber.log.Timber

/** Fills the state of the page of a series: seasons, episodes, the next one and all broadcasters. */
class SeriesLoader(
	private val item: CatalogItem,
	private val state: MutableStateFlow<DetailsState>,
	private val catalogRepository: CatalogRepository,
	private val mediathekRepository: MediathekRepository,
	private val unitedCatalog: UnitedCatalog
) {

	/** Further episodes and further broadcasters change the same list, one after the other. */
	private val offersMutex = Mutex()

	/** Then the page stays at this season, whatever is played next. */
	var hasPickedSeason = false

	/** Until then nobody can say that no broadcaster allows a download. */
	private var areOthersKnown = false

	/** Never ends, because the next episode changes with every one that was watched. */
	suspend fun load() = coroutineScope {
		val lastWatchedEpisode = mediathekRepository.getLastWatchedEpisode(item.libraryId)
			// the position changes all the time while a video is playing
			.distinctUntilChangedBy { it?.id to it?.isFinished }

		// a started download can be played even if the series can not be loaded
		val started = startedEpisode(lastWatchedEpisode.first())
		state.update { it.copy(nextEpisode = it.nextEpisode ?: started?.let { next -> UnitedEpisode(listOf(next.episode)) }) }

		val series = catalogRepository.loadSeries(item)
		val seasonCount = series.seasons.count { it.isNumbered }.takeIf { it > 0 }
		offersMutex.withLock {
			state.update { it.copy(item = series.item.copy(seasonCount = seasonCount)) }
			// after a failure the episodes that are loaded stay
			if (state.value.seriesOffers.isEmpty()) {
				showOffers(listOf(SeriesOffer(series.item, series.seasons.map { LoadedSeason(it) })))
			}
		}

		var isFirst = true
		lastWatchedEpisode.collect { lastWatched ->
			showNextEpisode(series, lastWatched)

			if (isFirst) {
				isFirst = false
				launch {
					loadFirstEpisodes()
					findOtherBroadcasters()
				}
			}
		}
	}

	private suspend fun showNextEpisode(series: SeriesDetails, lastWatched: PersistedMediathekShow?) {
		try {
			val next = catalogRepository.findNextEpisode(series, lastWatched)

			offersMutex.withLock {
				state.update { current ->
					current.copy(
						isLoading = false,
						error = null,
						nextEpisode = next?.let {
							findEpisode(current.seasons, it.episode.item.libraryId) ?: UnitedEpisode(listOf(it.episode))
						},
						// the list must not jump to another season while the user looks at it
						chosenSeasonTitle = current.chosenSeasonTitle ?: next?.seasonTitle
					)
				}
			}
			followOtherBroadcasters()
			loadAddressAhead()
		} catch (e: CancellationException) {
			throw e
		} catch (e: Exception) {
			Timber.w(e)
			// an episode that was found before can still be played
			state.update {
				val offer = if (it.nextEpisode == null) DownloadOffer.None else DownloadOffer.Allowed
				it.copy(isLoading = false, error = e, downloadOffer = offer)
			}
		}
	}

	/** The page is already complete without them, so nobody waits for this. */
	private suspend fun findOtherBroadcasters() {
		val main = state.value.seriesOffers.firstOrNull() ?: return
		val others = unitedCatalog.findSeriesOffers(main)
		areOthersKnown = true
		if (others.isEmpty()) {
			loadAddressAhead()
			return
		}

		offersMutex.withLock {
			showOffers(state.value.seriesOffers.take(1) + others)
		}
		followOtherBroadcasters()
		loadAddressAhead()
	}

	/** The last episode can have been watched at another broadcaster. */
	private suspend fun followOtherBroadcasters() {
		while (state.value.seriesOffers.size > 1) {
			val startedShows = mediathekRepository.getStartedShows().first()

			when (val next = findNextEpisode(state.value.seasons, startedShows)) {
				is UnitedNextEpisode.Found -> {
					state.update {
						it.copy(
							nextEpisode = next.episode,
							chosenSeasonTitle = if (hasPickedSeason) it.chosenSeasonTitle else next.season.title
						)
					}
					loadFirstEpisodes()
					return
				}

				is UnitedNextEpisode.NotLoaded -> {
					loadEpisodes(next.season)
					val season = state.value.seasons.find { it.title == next.season.title }
					// nothing new came, asking again would never end
					if (season?.openParts == next.season.openParts) return
				}

				null -> return
			}
		}
	}

	suspend fun loadFirstEpisodes() {
		val season = state.value.season

		if (season != null && season.episodes.isEmpty() && season.openParts.isNotEmpty()) {
			loadEpisodes(season)
		}
	}

	/** The next page of every broadcaster that has one. */
	suspend fun loadEpisodes(season: UnitedSeason) {
		offersMutex.withLock {
			// it can have changed while waiting
			val current = state.value.seasons.find { it.title == season.title } ?: return
			state.update { it.copy(isLoadingEpisodes = true, haveEpisodesFailed = false) }

			try {
				showOffers(unitedCatalog.loadMoreEpisodes(state.value.seriesOffers, current))
				state.update { it.copy(isLoadingEpisodes = false) }
			} catch (e: CancellationException) {
				state.update { it.copy(isLoadingEpisodes = false) }
				throw e
			} catch (e: Exception) {
				Timber.w(e)
				state.update { it.copy(isLoadingEpisodes = false, haveEpisodesFailed = true) }
			}
		}
	}

	private fun showOffers(offers: List<SeriesOffer>) {
		val seasons = uniteSeries(offers)
		unitedCatalog.rememberEpisodes(seasons, offers.first().item.title)

		state.update { current ->
			current.copy(
				seriesOffers = offers,
				offers = offers.map { it.item },
				seasons = seasons,
				nextEpisode = current.nextEpisode?.let { findEpisode(seasons, it.shown.item.libraryId) ?: it }
			)
		}
	}

	/** So the big button starts the video faster. */
	suspend fun loadAddressAhead() {
		val nextEpisode = state.value.nextEpisode
		if (nextEpisode == null) {
			state.update { it.copy(downloadOffer = DownloadOffer.None) }
			return
		}
		val episode = nextEpisode.shown.item
		state.update { it.copy(downloadOffer = DownloadOffer.Loading) }

		try {
			val shows = unitedCatalog.loadBestFirst(unitedCatalog.offersOf(episode), catalogRepository::loadVideoAhead)
			state.update {
				val playing = it.playing(shows)
				val isUncertain = playing.downloadOffer == DownloadOffer.Refused && !areOthersKnown
				if (isUncertain) playing.copy(downloadOffer = DownloadOffer.Loading) else playing
			}
		} catch (e: CancellationException) {
			throw e
		} catch (e: Exception) {
			// the buttons load it again and show the error
			Timber.w(e, "could not load the address ahead")
			state.update { it.copy(downloadOffer = if (nextEpisode.isBlocked) DownloadOffer.None else DownloadOffer.Allowed) }
		}
	}
}

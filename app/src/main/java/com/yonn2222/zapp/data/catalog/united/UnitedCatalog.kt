package com.yonn2222.zapp.data.catalog.united

import com.yonn2222.zapp.BuildConfig
import com.yonn2222.zapp.data.catalog.Broadcaster
import com.yonn2222.zapp.data.catalog.CatalogItem
import com.yonn2222.zapp.data.catalog.CatalogItemKind
import com.yonn2222.zapp.data.catalog.CatalogRepository
import com.yonn2222.zapp.data.catalog.CatalogSource
import com.yonn2222.zapp.data.catalog.ChannelFilter
import com.yonn2222.zapp.data.catalog.EpisodePage
import com.yonn2222.zapp.data.catalog.ItemCache
import com.yonn2222.zapp.data.catalog.comparableTitle
import com.yonn2222.zapp.data.catalog.findEpisodeAfter
import com.yonn2222.zapp.data.catalog.haveSameLength
import com.yonn2222.zapp.data.catalog.number
import com.yonn2222.zapp.data.library.MediathekShow
import com.yonn2222.zapp.data.library.toCatalogItem
import com.yonn2222.zapp.data.settings.Setting
import java.io.IOException
import java.util.concurrent.ConcurrentHashMap
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeoutOrNull
import timber.log.Timber

private val SOURCE_TIMEOUT = 10.seconds

/** A season of a running show is long, the episode that is played is on one of the first pages. */
private const val MAX_PAGES_TO_FIND_AN_EPISODE = 10

/** Series and films that several broadcasters offer. */
class UnitedCatalog(
	private val catalogRepository: CatalogRepository,
	private val sources: List<CatalogSource>,
	/** The user can change it at any time, so it is asked again for every loading. */
	private val channelFilter: () -> ChannelFilter,
	/** What other broadcasters have under a title. */
	private val cache: ItemCache,
	private val listedVideos: ListedVideos,
	/** Broadcaster the user chose, by the title of the series or film. */
	private val choices: Setting<Map<String, String>>
) {

	private class Known(val offers: List<CatalogItem>, val title: String)

	/** Who offers a video, by the library id of each offer. Learned by the details page and the player. */
	private val known = ConcurrentHashMap<String, Known>()

	/** @param title of the series or film, the choice of the user is remembered for it */
	fun remember(offers: List<CatalogItem>, title: String) {
		if (offers.size > 1) {
			val entry = Known(offers, title)
			offers.forEach { known[it.libraryId] = entry }
		}
	}

	fun rememberEpisodes(seasons: List<UnitedSeason>, seriesTitle: String) {
		seasons.forEach { season ->
			season.episodes.forEach { episode -> remember(episode.offers.map { it.item }, seriesTitle) }
		}
	}

	/** @return everybody who is known to offer this video, at least the item itself */
	fun offersOf(item: CatalogItem): List<CatalogItem> {
		val offers = known[item.libraryId]?.offers ?: return listOf(item)
		// another profile can have learned them
		return offers.filter { it.libraryId == item.libraryId || channelFilter().shows(it) }
	}

	fun hasSeveralOffers(libraryId: String): Boolean = known.containsKey(libraryId)

	fun choose(title: String, broadcaster: Broadcaster) {
		choices.set(choices.value.value + (comparableTitle(title) to broadcaster.key))
	}

	/**
	 * Asks everybody who offers a video, and the list of the classic mode if they give nothing.
	 *
	 * @return the video of the best one that can play it
	 * @throws Exception the error of the first offer if nobody can
	 */
	suspend fun loadBest(offers: List<CatalogItem>): MediathekShow {
		return loadBestFirst(offers, catalogRepository::loadVideo).first()
	}

	/** One broadcaster can have nothing to store where another one has a file. */
	suspend fun loadForDownload(item: CatalogItem): MediathekShow {
		val shows = loadBestFirst(offersOf(item), catalogRepository::loadVideo)
		return shows.find { it.hasAnyDownloadQuality() } ?: shows.first()
	}

	/** @return the video of everybody who can play it, at least one, see [loadBest] */
	suspend fun loadBestFirst(offers: List<CatalogItem>, load: suspend (CatalogItem) -> MediathekShow): List<MediathekShow> {
		val results = coroutineScope {
			offers.map { offer -> async { runCatching { offer.source to loadInTime(offer, load) } } }.awaitAll()
		}
		currentCoroutineContext().ensureActive()
		val shows = results.mapNotNull { it.getOrNull() }.toMap()
		if (shows.values.none(::isEnough)) {
			val listed = listedVideos.find(offers, results.mapNotNull { it.exceptionOrNull() })
			if (listed != null) return listOf(listed)
		}
		if (shows.isEmpty()) {
			results.first().getOrThrow()
		}

		val title = known[offers.first().libraryId]?.title ?: offers.first().title
		val chosen = choices.value.value[comparableTitle(title)]
		val videoOffers = shows.map { (broadcaster, show) ->
			// the answers do not tell the languages, so those can not decide
			VideoOffer(
				broadcaster,
				hasPreferredLanguage = true,
				isFromOwnChannel = channelFilter().isOwnChannel(broadcaster, show.channel),
				hasHighQuality = show.hlsUrl != null || show.videoUrlHd != null
			)
		}
		val best = bestOffersFirst(videoOffers, Broadcaster.entries.find { it.key == chosen }, channelFilter().broadcasters)

		return best.map { shows.getValue(it.broadcaster) }
	}

	/** Playing is enough if this build has no downloads. */
	private fun isEnough(show: MediathekShow): Boolean = !BuildConfig.DOWNLOADS_ENABLED || show.hasAnyDownloadQuality()

	/** Nobody waits for a slow broadcaster, another one or the list can have the video. */
	private suspend fun loadInTime(offer: CatalogItem, load: suspend (CatalogItem) -> MediathekShow): MediathekShow {
		return withTimeoutOrNull(SOURCE_TIMEOUT) { load(offer) } ?: throw IOException("${offer.source} takes too long.")
	}

	/** @return the same series or film at the other broadcasters, as far as titles tell */
	suspend fun findOffers(item: CatalogItem): List<CatalogItem> = coroutineScope {
		channelFilter().broadcasters
			.filter { it != item.source }
			.map { broadcaster -> async { findOffers(item, broadcaster) } }
			.awaitAll()
			.flatten()
	}

	/** @return the broadcasters whose episodes prove that they have the same series */
	suspend fun findSeriesOffers(main: SeriesOffer): List<SeriesOffer> {
		val offers = mutableListOf<SeriesOffer>()

		for (item in findOffers(main.item)) {
			if (offers.any { it.item.source == item.source }) continue

			val offer = loadOffer(item, main) ?: continue
			if (isSameSeries(main, offer)) {
				offers += offer
			}
		}

		return offers
	}

	/**
	 * Loads the next page of every broadcaster that has more episodes of this season. One that fails is
	 * asked again with the next page.
	 *
	 * @throws Exception if all of them fail
	 */
	suspend fun loadMoreEpisodes(offers: List<SeriesOffer>, season: UnitedSeason): List<SeriesOffer> {
		var changedOffers = offers
		val errors = mutableListOf<Exception>()

		for (part in season.openParts) {
			val pageKey = part.season.pages.lastOrNull()?.nextPage
			val page = try {
				catalogRepository.loadEpisodes(part.series, part.season.season, pageKey)
			} catch (e: Exception) {
				currentCoroutineContext().ensureActive()
				Timber.w(e, "no more episodes of %s", part.series.source)
				errors += e
				continue
			}

			changedOffers = changedOffers.map { offer ->
				if (offer.item.libraryId != part.series.libraryId) return@map offer

				offer.copy(
					seasons = offer.seasons.map {
						if (it.season.key == part.season.season.key) it.copy(pages = it.pages + page) else it
					}
				)
			}
		}

		if (errors.isNotEmpty() && errors.size == season.openParts.size) {
			throw errors.first()
		}
		return changedOffers
	}

	/**
	 * Also learns who else offers the played video.
	 *
	 * @return the episode after this one, at whatever broadcaster has it, null for films
	 */
	suspend fun findEpisodeAfter(show: MediathekShow): CatalogItem? {
		val item = show.toCatalogItem() ?: return null
		val seriesId = item.seriesId

		if (seriesId == null) {
			remember(listOf(item) + findOffers(item).distinctBy { it.source }, item.title)
			return null
		}

		val ownNext = catalogRepository.findEpisodeAfter(show)
		val series = catalogRepository.loadSeries(
			CatalogItem(seriesId.substringAfter(':'), item.source, CatalogItemKind.Series, title = show.topic)
		)
		val seasons = series.seasons.map { season ->
			val pages = if (season.title == show.seasonTitle) loadPagesUpTo(series.item, LoadedSeason(season), item) else emptyList()
			LoadedSeason(season, pages)
		}
		val main = SeriesOffer(series.item, seasons)
		val others = findSeriesOffers(main)

		if (others.isEmpty()) {
			return ownNext
		}

		val united = uniteSeries(listOf(main) + others)
		rememberEpisodes(united, series.item.title)

		return episodeAfter(united, item.libraryId, ownNext)?.shown?.item
	}

	private suspend fun findOffers(item: CatalogItem, broadcaster: Broadcaster): List<CatalogItem> {
		val key = "${broadcaster.key}:${item.kind}:${comparableTitle(item.title)}"
		cache.get(key)?.let { return it.filter(channelFilter()::shows) }
		val source = sources.find { it.broadcaster == broadcaster } ?: return emptyList()

		val results = try {
			withTimeoutOrNull(SOURCE_TIMEOUT) { source.search(item.title) }
		} catch (e: Exception) {
			currentCoroutineContext().ensureActive()
			Timber.w(e, "could not look for offers of %s", broadcaster)
			null
		}
		// a failed request is not remembered and asked again next time
		val found = results?.results ?: return emptyList()

		val offers = found.map { it.item }.filter { offer ->
			offer.kind == item.kind &&
				comparableTitle(offer.title) == comparableTitle(item.title) &&
				(offer.kind != CatalogItemKind.Video || haveSameLength(offer, item))
		}
		// all profiles share them, so only the answer is filtered
		cache.put(key, offers)

		return offers.filter(channelFilter()::shows)
	}

	/** @return the series with the first page of every season that is loaded in [main], there is nothing to compare without */
	private suspend fun loadOffer(item: CatalogItem, main: SeriesOffer): SeriesOffer? {
		return try {
			val series = catalogRepository.loadSeries(item)
			val openNumbers = main.seasons.filter { it.pages.isNotEmpty() }.map { it.season.number }

			SeriesOffer(
				series.item,
				series.seasons.map { season ->
					val pages = if (season.number in openNumbers) {
						listOf(catalogRepository.loadEpisodes(series.item, season, null))
					} else {
						emptyList()
					}
					LoadedSeason(season, pages)
				}
			)
		} catch (e: Exception) {
			currentCoroutineContext().ensureActive()
			Timber.w(e, "could not load the series of %s", item.source)
			null
		}
	}

	private suspend fun loadPagesUpTo(series: CatalogItem, season: LoadedSeason, episode: CatalogItem): List<EpisodePage> {
		var loaded = season

		do {
			val pageKey = loaded.pages.lastOrNull()?.nextPage
			val page = catalogRepository.loadEpisodes(series, loaded.season, pageKey)
			loaded = loaded.copy(pages = loaded.pages + page)
			val isFound = loaded.episodes.any { it.item.libraryId == episode.libraryId }
		} while (!isFound && loaded.hasMoreEpisodes && loaded.pages.size < MAX_PAGES_TO_FIND_AN_EPISODE)

		return loaded.pages
	}
}

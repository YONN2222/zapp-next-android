package com.yonn2222.zapp.data.catalog

import com.yonn2222.zapp.data.library.MediathekShow
import com.yonn2222.zapp.data.network.TooManyRequestsException
import com.yonn2222.zapp.data.personal.genreOf
import java.io.IOException
import java.util.concurrent.ConcurrentHashMap
import kotlin.coroutines.CoroutineContext
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.merge
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import timber.log.Timber

/** Mixes the content of all broadcasters. A failing source never breaks a page. */
class CatalogRepository(
	private val sources: List<CatalogSource>,
	private val rowGroups: RowGroups,
	homeRowsFile: HomeRowsFile,

	/** The user can change it at any time, so it is asked again for every loading. */
	private val channelFilter: () -> ChannelFilter,
	private val currentMillis: () -> Long = System::currentTimeMillis,

	/** Where the device is, null if nobody knows. */
	private val currentCountry: suspend () -> String? = { null },

	/** The rows of home that are switched on, null for all. */
	private val homeGroups: () -> Set<String>? = { null },

	/** The answers are large, so they are never parsed on the main thread. */
	private val parsingContext: CoroutineContext = Dispatchers.Default
) {

	private val rowsCache = RowsCache(homeRowsFile, currentMillis)
	private val seriesCache = ConcurrentHashMap<String, Cached<SeriesDetails>>()
	private val episodesCache = ConcurrentHashMap<Triple<String, String, String?>, Cached<EpisodePage>>()
	private val videosAhead = ConcurrentHashMap<String, Cached<MediathekShow>>()

	/**
	 * Emits the last known rows at once and then the current rows, one broadcaster after the other.
	 * Without known rows it emits as soon as the first broadcaster has answered.
	 *
	 * There are no rows if the user has switched off all channels that have some on this page.
	 *
	 * @param isRefresh asks the broadcasters even if the known rows are still fresh
	 * @throws CatalogUnavailableException if no source has any rows
	 */
	fun loadPage(wantedPage: CatalogPage, isRefresh: Boolean = false): Flow<List<CatalogRow>> = flow {
		val filter = channelFilter()
		// children have one page for everything
		val page = if (filter.isForKids) CatalogPage.Kids else wantedPage

		rowsCache.readFromDisk(sources.map { it.broadcaster }, page)

		val askedSources = sourcesToAsk(filter)
		val knownRows = askedSources.flatMap { rowsCache.get(it.broadcaster, page) }
		if (knownRows.isNotEmpty()) {
			emit(filter.visibleRows(knownRows))
		}

		val rowsBySource = mutableMapOf<Broadcaster, List<CatalogRow>>()
		fun visibleRows() = filter.visibleRows(askedSources.flatMap { rowsBySource[it.broadcaster].orEmpty() })

		askedSources
			.map { source -> flow { emit(source.broadcaster to loadRows(source, page, isRefresh)) } }
			.merge()
			.collect { (broadcaster, rows) ->
				if (rows != null) {
					rowsBySource[broadcaster] = rows

					// rows that are already visible only change once
					if (knownRows.isEmpty()) {
						emit(visibleRows())
					}
				}
			}

		if (rowsBySource.isEmpty()) {
			throw CatalogUnavailableException()
		}
		emit(visibleRows())
	}.distinctUntilChanged().flowOn(parsingContext)

	/** Only looked up if it makes a difference for these rows. */
	suspend fun country(rows: List<CatalogRow>): String? {
		return if (rows.any { row -> row.items.any { it.countryLimit != null } }) currentCountry() else null
	}

	/** Loads the following items of a row, which ends here if that fails. */
	suspend fun loadNextRowPage(row: CatalogRow): RowPage = withContext(parsingContext) {
		val filter = channelFilter()
		val source = sourcesToAsk(filter).find { row.id.startsWith("${it.broadcaster.key}:") }

		if (row.nextPage == null || source == null) {
			return@withContext RowPage(emptyList(), nextPage = null)
		}

		val page = source.loadRowPage(row.nextPage)
		page.copy(items = filter.visibleItems(page.items, row))
	}

	/** Joined rows of all pages that are loaded, to find more of a genre without asking anybody. */
	fun loadedRows(): List<JoinedRow> {
		val rows = rowsCache.getAll().filterNot { it.isStage }

		return joinRows(channelFilter().visibleRows(rows), defaultRowOrder(rowGroups))
	}

	/** Loads the list of seasons, their episodes follow with [loadEpisodes]. */
	suspend fun loadSeries(item: CatalogItem): SeriesDetails {
		checkAge(item.minimumAge)
		val series = seriesCache.getOrLoad(item.libraryId) {
			val series = ask(item) { loadSeries(item) }
			// extras and specials have no number
			series.copy(seasons = series.seasons.sortedBy { it.number ?: Int.MAX_VALUE })
		}

		// the player loads a series without knowing its pictures
		return series.copy(
			item = series.item.copy(
				title = item.title,
				landscapeImageUrl = series.item.landscapeImageUrl ?: item.landscapeImageUrl,
				portraitImageUrl = series.item.portraitImageUrl ?: item.portraitImageUrl
			)
		)
	}

	/** @param pageKey [EpisodePage.nextPage] of the previous part, null for the first one */
	suspend fun loadEpisodes(series: CatalogItem, season: Season, pageKey: String?): EpisodePage {
		val loadedPage = episodesCache.getOrLoad(Triple(series.libraryId, season.key, pageKey)) {
			val page = season.firstPage.takeIf { pageKey == null }
				?: ask(series) { loadEpisodes(series, season, pageKey) }

			// nobody is asked if it makes no difference
			val country = if (page.episodes.any { it.countryLimit != null }) currentCountry() else null

			page.copy(
				episodes = page.episodes.distinctBy { it.item.libraryId }.map { episode ->
					episode.copy(
						isBlocked = episode.isBlocked || episode.countryLimit?.blocks(country) == true,
						item = episode.item.copy(
							seriesId = series.libraryId,
							seasonTitle = season.title,
							episodeNumber = episode.number,
							availableUntil = episode.availableUntil
						)
					)
				}
			)
		}

		val filter = channelFilter()
		return loadedPage.copy(episodes = loadedPage.episodes.filter { filter.isYoungEnough(it.item.minimumAge) })
	}

	/** Loads a video that is probably played next. Its addresses are used by [loadVideo], but only once and not for long. */
	suspend fun loadVideoAhead(item: CatalogItem): MediathekShow {
		checkAge(item.minimumAge)
		val known = videosAhead[item.libraryId]?.takeIf { it.isFresh(currentMillis(), ADDRESS_LIFETIME) }

		val show = known?.value ?: requestVideo(item).also { videosAhead[item.libraryId] = Cached(it, currentMillis()) }
		checkAge(show.minimumAge)
		return show
	}

	/** @return show that can be saved to the library, not cached because video urls expire */
	suspend fun loadVideo(item: CatalogItem): MediathekShow {
		checkAge(item.minimumAge)
		val known = videosAhead.remove(item.libraryId)?.takeIf { it.isFresh(currentMillis(), ADDRESS_LIFETIME) }

		val show = known?.value ?: requestVideo(item)
		// some broadcasters only name the age on the page of the video
		checkAge(show.minimumAge)
		return show
	}

	/** Lists already leave these out, this also stops links and what was saved before. */
	private fun checkAge(minimumAge: Int?) {
		if (!channelFilter().isYoungEnough(minimumAge)) {
			throw CatalogUnavailableException()
		}
	}

	private suspend fun requestVideo(item: CatalogItem): MediathekShow = withContext(parsingContext) {
		complete(ask(item) { loadVideo(item) }, item)
	}

	/** @return the show with what only the item of the catalog knows */
	fun complete(show: MediathekShow, item: CatalogItem): MediathekShow = show.copy(
		apiId = item.libraryId,
		imageUrl = item.landscapeImageUrl ?: item.portraitImageUrl ?: show.imageUrl,
		detailsUrl = item.detailsUrl,
		seriesId = item.seriesId,
		seasonTitle = item.seasonTitle,
		episodeNumber = item.episodeNumber,
		genre = genreOf(item),
		availableUntil = item.availableUntil ?: show.availableUntil,
		minimumAge = listOfNotNull(item.minimumAge, show.minimumAge).maxOrNull()
	)

	/** @return title of the series of an episode, as far as it is known */
	fun seriesTitle(item: CatalogItem): String? {
		return item.seriesId?.let { seriesCache[it] }?.value?.item?.title ?: item.subtitle
	}

	/** @return group of the first genre row with this video or its series, null if none is loaded */
	private fun genreOf(item: CatalogItem): String? {
		val libraryIds = setOf(item.libraryId, item.seriesId)

		return CatalogPage.entries
			.flatMap { page -> rowsCache.get(item.source, page) }
			.filter { row -> row.group?.let(rowGroups::isGenre) == true }
			.find { row -> row.items.any { it.libraryId in libraryIds } }
			?.group
	}

	/** An expired value is better than an error, for example without internet. */
	private suspend fun <K : Any, V> ConcurrentHashMap<K, Cached<V>>.getOrLoad(
		key: K,
		load: suspend () -> V
	): V {
		val cached = this[key]

		if (cached != null && cached.isFresh(currentMillis())) {
			return cached.value
		}

		return try {
			withContext(parsingContext) { load() }.also { this[key] = Cached(it, currentMillis()) }
		} catch (e: CancellationException) {
			throw e
		} catch (e: Exception) {
			// also a broken answer, for example the login page of a hotel
			cached?.value ?: throw e
		}
	}

	/** @return null if there are no rows, neither new nor cached */
	private suspend fun loadRows(source: CatalogSource, page: CatalogPage, isRefresh: Boolean): List<CatalogRow>? {
		val groups = if (page == CatalogPage.Home) homeGroups() else null
		val freshRows = rowsCache.getFresh(source.broadcaster, page, groups)
		if (!isRefresh && freshRows != null) {
			return freshRows
		}

		val loaded = loadOrNull(source) { if (groups == null) source.loadPage(page) else source.loadHome(groups) }
		val rows = cleanUp(source.broadcaster, loaded.orEmpty())
		if (rows.isEmpty()) {
			return rowsCache.get(source.broadcaster, page).ifEmpty { null }
		}

		rowsCache.put(source.broadcaster, page, rows, groups)

		return rows
	}

	private fun cleanUp(broadcaster: Broadcaster, rows: List<CatalogRow>): List<CatalogRow> {
		return rows
			.filter { it.items.isNotEmpty() }
			.map { row ->
				row.copy(
					id = "${broadcaster.key}:${row.id}",
					group = rowGroups.groupOf(row.title, row.id),
					items = row.items.distinctBy { it.libraryId }
				)
			}
	}

	/** @return null if the source fails or takes too long */
	private suspend fun <T> loadOrNull(
		source: CatalogSource,
		load: suspend () -> List<T>
	): List<T>? {
		return try {
			withTimeoutOrNull(SOURCE_TIMEOUT) { load() }
		} catch (e: Exception) {
			// only a cancelled page load must stop here, everything else is a problem of the source
			currentCoroutineContext().ensureActive()
			Timber.w(e, "source %s failed", source.broadcaster)
			null
		}
	}

	/** Nothing may be asked in the background from a broadcaster that is switched off. */
	fun isSwitchedOn(broadcaster: Broadcaster): Boolean = broadcaster in channelFilter().broadcasters

	private fun sourcesToAsk(filter: ChannelFilter): List<CatalogSource> {
		return filter.broadcasters.mapNotNull { broadcaster -> sources.find { it.broadcaster == broadcaster } }
	}

	/** Also asks a broadcaster that is switched off, because the user can still open what is saved. */
	private suspend fun <T> ask(item: CatalogItem, request: suspend CatalogSource.() -> T): T {
		try {
			return sources.first { it.broadcaster == item.source }.request()
		} catch (e: TooManyRequestsException) {
			throw BroadcasterRestsException(item.source)
		}
	}

	private companion object {
		val SOURCE_TIMEOUT = 10.seconds
		val ADDRESS_LIFETIME = 5.minutes
	}
}

class CatalogUnavailableException : IOException("No catalog source could be loaded.")

/** First elements of all lists, then all second elements and so on. */
fun <T> interleave(lists: List<List<T>>): List<T> {
	val longestSize = lists.maxOfOrNull { it.size } ?: 0

	return (0 until longestSize).flatMap { index ->
		lists.mapNotNull { list -> list.getOrNull(index) }
	}
}

package com.yonn2222.zapp.data.personal

import com.yonn2222.zapp.data.catalog.CatalogItem
import com.yonn2222.zapp.data.catalog.CatalogItemKind
import com.yonn2222.zapp.data.catalog.CatalogRepository
import com.yonn2222.zapp.data.catalog.CatalogSource
import com.yonn2222.zapp.data.catalog.ChannelFilter
import com.yonn2222.zapp.data.catalog.ItemCache
import com.yonn2222.zapp.data.catalog.JoinedRow
import com.yonn2222.zapp.data.catalog.RowGroups
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import timber.log.Timber

/** "Mehr davon" on a details page. */
const val MIN_SIMILAR_ON_DETAILS = 3

/** "Weil du ... geschaut hast" on home. */
const val MIN_SIMILAR_ON_HOME = 5
private const val MAX_ITEMS = 24
private val SOURCE_TIMEOUT = 10.seconds

class SimilarShows(
	private val catalogRepository: CatalogRepository,
	private val sources: List<CatalogSource>,
	private val rowGroups: RowGroups,
	/** The user can change it at any time, so it is asked again for every loading. */
	private val channelFilter: () -> ChannelFilter,
	/** Recommendations by the library id of the show. */
	private val cache: ItemCache
) {

	/**
	 * What the broadcaster recommends for a show, then others of its genre from the rows that are loaded.
	 *
	 * @param genre looked up in the loaded rows if the caller does not know it
	 */
	suspend fun find(
		item: CatalogItem,
		genre: String? = null,
		leavingOut: ShowKeys = ShowKeys(),
		minimum: Int = MIN_SIMILAR_ON_DETAILS
	): List<CatalogItem> = withContext(Dispatchers.Default) {
		val recommended = loadRecommendations(item).filter(channelFilter()::shows)
		val rows = catalogRepository.loadedRows()

		leavingOut.add(item)
		chooseSimilarShows(recommended, genre ?: genreOf(item, rows, rowGroups), rows, leavingOut, minimum)
	}

	/** Empty if the broadcaster does not recommend anything or can not be asked. */
	private suspend fun loadRecommendations(item: CatalogItem): List<CatalogItem> {
		cache.get(item.libraryId)?.let { return it }
		if (!catalogRepository.isSwitchedOn(item.source)) {
			return emptyList()
		}

		val items = try {
			withTimeoutOrNull(SOURCE_TIMEOUT) {
				sources.find { it.broadcaster == item.source }?.loadRecommendations(item)
			}
		} catch (e: Exception) {
			currentCoroutineContext().ensureActive()
			Timber.w(e, "no recommendations of %s", item.source)
			null
		}
		if (!items.isNullOrEmpty()) cache.put(item.libraryId, items)

		return items.orEmpty()
	}
}

/**
 * First what the source recommends, then shows of the same genre group. Empty if there are too few.
 *
 * @param rows joined rows that are loaded anyway
 */
fun chooseSimilarShows(
	recommended: List<CatalogItem>,
	genre: String?,
	rows: List<JoinedRow>,
	leavingOut: ShowKeys,
	minimum: Int
): List<CatalogItem> {
	val sameGenre = rows.filter { it.group == genre && genre != null }.flatMap { it.items }
	val chosen = (recommended + sameGenre).filter { it.kind != CatalogItemKind.Live && leavingOut.add(it) }

	return if (chosen.size >= minimum) chosen.take(MAX_ITEMS) else emptyList()
}

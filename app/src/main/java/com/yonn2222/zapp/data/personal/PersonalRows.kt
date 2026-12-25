package com.yonn2222.zapp.data.personal

import com.yonn2222.zapp.data.catalog.CatalogItem
import com.yonn2222.zapp.data.catalog.CatalogItemKind
import com.yonn2222.zapp.data.catalog.JoinedRow
import com.yonn2222.zapp.data.catalog.RowGroups
import com.yonn2222.zapp.data.collections.CollectionRepository
import com.yonn2222.zapp.data.history.HistoryEntry
import com.yonn2222.zapp.data.history.HistoryRepository
import com.yonn2222.zapp.data.library.MediathekRepository
import com.yonn2222.zapp.data.library.PersistedMediathekShow
import com.yonn2222.zapp.data.library.SavedItemRepository
import com.yonn2222.zapp.data.library.toCatalogItem
import com.yonn2222.zapp.data.profiles.ActiveProfile
import com.yonn2222.zapp.data.settings.AppSettings
import com.yonn2222.zapp.data.settings.BECAUSE_WATCHED
import com.yonn2222.zapp.data.settings.EXPIRING_SOON
import com.yonn2222.zapp.data.settings.FOR_YOU
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import org.joda.time.DateTime

/**
 * The rows of home that are made for the profile. Tips are chosen once after the start and again
 * after a show was finished, not while somebody looks at them.
 */
class PersonalRows(
	private val historyRepository: HistoryRepository,
	private val savedItemRepository: SavedItemRepository,
	private val mediathekRepository: MediathekRepository,
	collectionRepository: CollectionRepository,
	private val settings: AppSettings,
	private val activeProfile: ActiveProfile,
	private val similarShows: SimilarShows,
	private val rowGroups: RowGroups
) {

	/** Everything that makes a new choice necessary. */
	private data class Reason(
		val profileId: String,
		val lastFinished: String?,
		val remembersHistory: Boolean,
		val channels: Any,
		val asksForSimilar: Boolean
	)

	private class Chosen(val profileId: String, val rows: List<JoinedRow>)

	private val mutex = Mutex()
	private var reason: Reason? = null
	private val chosen = MutableStateFlow(Chosen("", emptyList()))

	/** Nothing is chosen here, so what was just saved is there at once. */
	private val expiring: Flow<List<CatalogItem>> = combine(
		savedItemRepository.getSavedItems(),
		collectionRepository.getCollections(),
		mediathekRepository.getStartedShows()
	) { saved, collections, started ->
		expiringSoon(saved + collections.flatMap { it.shows }.mapNotNull { it.item }, started, DateTime.now())
	}.distinctUntilChanged()

	/** Of the active profile, empty rows are left out. The titles of "because" rows are the watched show. */
	val rows: Flow<List<JoinedRow>> = combine(chosen, activeProfile.id, expiring) { chosen, profileId, expiring ->
		val rows = if (chosen.profileId == profileId) chosen.rows + row(EXPIRING_SOON, expiring) else emptyList()
		rows.filter { it.items.isNotEmpty() }
	}

	/** Call it whenever the rows of home are completely loaded, most calls have nothing to do. */
	suspend fun update(loaded: List<JoinedRow>, now: DateTime = DateTime.now()) = mutex.withLock {
		val profileId = activeProfile.id.value
		val history = historyRepository.getEntries().first()
		val lastFinished = history.find { it.isFinished }
		val remembersHistory = settings.remembersHistory.value.value
		// a row that is off is not asked for
		val asksForSimilar = BECAUSE_WATCHED !in settings.homeRows.value.value.hiddenKeys
		val newReason = Reason(
			profileId,
			lastFinished?.id,
			remembersHistory,
			settings.broadcasters.value.value to settings.channelsOff.value.value,
			asksForSimilar
		)

		if (loaded.isEmpty() || newReason == reason) {
			return@withLock
		}

		val rows = mutableListOf<JoinedRow>()
		if (remembersHistory) {
			val shows = history.map(::toUserShow) + savedShows(loaded)
			val started = mediathekRepository.getStartedShows().first().map(::toUserShow)
			// they are in "continue watching" or already seen
			val known = ShowKeys(shows + started)
			val candidates = loaded.map { row -> row.copy(items = row.items.filter { it !in known }) }

			val forYou = chooseForYou(candidates, shows, rowGroups, now)
			rows += row(FOR_YOU, forYou)
			forYou.forEach { known.add(it) }
			if (asksForSimilar) becauseRow(lastFinished, known)?.let { rows += it }
		}

		chosen.value = Chosen(profileId, rows)
		reason = newReason
	}

	private fun row(key: String, items: List<CatalogItem>, title: String = "") = JoinedRow(key, title, items, parts = emptyList())

	/** The reason has to be true, so there is only a row for the show that was finished last. */
	private suspend fun becauseRow(entry: HistoryEntry?, known: ShowKeys): JoinedRow? {
		val item = entry?.let(::shownItem) ?: return null
		val items = similarShows.find(item, entry.genre, known, MIN_SIMILAR_ON_HOME)

		return row(BECAUSE_WATCHED, items, title = item.title)
	}

	/** The series or film with its name. Null for shows of the classic search, no source knows them. */
	private fun shownItem(entry: HistoryEntry): CatalogItem? {
		val video = entry.show.toCatalogItem() ?: return null
		val seriesId = entry.seriesId ?: return video

		return CatalogItem(seriesId.substringAfter(':'), video.source, CatalogItemKind.Series, entry.seriesTitle ?: entry.title)
	}

	private suspend fun savedShows(rows: List<JoinedRow>): List<UserShow> {
		return savedItemRepository.getSavedTitles().first().mapNotNull { title ->
			title.item?.let { item ->
				UserShow(item.libraryId, item.title, item.kind, genreOf(item, rows, rowGroups), title.savedAt, null)
			}
		}
	}

	/** One playing. Every episode counts for its series. */
	private fun toUserShow(entry: HistoryEntry): UserShow {
		val isSeries = entry.seriesId != null || entry.seriesTitle != null

		return UserShow(
			showId = entry.seriesId ?: entry.showId,
			title = entry.seriesTitle ?: entry.title,
			kind = if (isSeries) CatalogItemKind.Series else CatalogItemKind.Video,
			group = entry.genre,
			date = entry.end,
			watchedShare = entry.share
		)
	}

	/** Only to know what was started, the history does not have those from before it was switched on. */
	private fun toUserShow(started: PersistedMediathekShow): UserShow {
		val show = started.mediathekShow
		val seriesId = show.seriesId

		return UserShow(
			showId = seriesId ?: show.apiId,
			title = if (seriesId == null) show.title else show.topic,
			kind = if (seriesId == null) CatalogItemKind.Video else CatalogItemKind.Series,
			group = show.genre,
			date = DateTime(0),
			watchedShare = started.progress.toDouble()
		)
	}
}

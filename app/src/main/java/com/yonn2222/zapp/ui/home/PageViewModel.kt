package com.yonn2222.zapp.ui.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.yonn2222.zapp.data.catalog.CURRENT_TOPICS
import com.yonn2222.zapp.data.catalog.CatalogItem
import com.yonn2222.zapp.data.catalog.CatalogPage
import com.yonn2222.zapp.data.catalog.CatalogRepository
import com.yonn2222.zapp.data.catalog.CatalogRow
import com.yonn2222.zapp.data.catalog.CatalogUnavailableException
import com.yonn2222.zapp.data.catalog.HomeFilter
import com.yonn2222.zapp.data.catalog.JoinedRow
import com.yonn2222.zapp.data.catalog.RowGroups
import com.yonn2222.zapp.data.catalog.defaultRowOrder
import com.yonn2222.zapp.data.catalog.heroItems
import com.yonn2222.zapp.data.catalog.joinRows
import com.yonn2222.zapp.data.catalog.removeRepeatedShows
import com.yonn2222.zapp.data.catalog.withoutHeroInFront
import com.yonn2222.zapp.data.library.MediathekRepository
import com.yonn2222.zapp.data.personal.PersonalRows
import com.yonn2222.zapp.data.search.OwnRow
import com.yonn2222.zapp.data.settings.AppSettings
import com.yonn2222.zapp.data.settings.EntryOrder
import com.yonn2222.zapp.data.settings.arrangedHome
import com.yonn2222.zapp.data.settings.defaultHomeEntries
import com.yonn2222.zapp.data.settings.isInSeason
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** More only makes a category page longer, all genres are in the search. */
private const val MAX_CATEGORY_ROWS = 10

data class PageState(
	val rows: List<JoinedRow> = emptyList(),
	val isLoading: Boolean = true,

	/** The user has switched off everything that has rows on this page. */
	val areChannelsOff: Boolean = false,

	// only for home
	val heroItems: List<CatalogItem> = emptyList(),
	/** Keys of all visible entries, also of those that are not part of [rows]. */
	val entries: List<String> = emptyList(),
	/** Null for a home the user has arranged, which has no limit. */
	val maximumRows: Int? = null
)

/** What the rows are made of. */
private data class Content(
	val rows: List<CatalogRow>,
	val personal: List<JoinedRow>,
	val country: String?,
	val finishedIds: Set<String>
)

/** What the user has set up for home. */
private data class Choices(val order: EntryOrder, val ownRows: List<OwnRow>, val showsHero: Boolean)

/** Rows of home or of one category. */
class PageViewModel(
	private val page: CatalogPage,
	private val catalogRepository: CatalogRepository,
	private val rowGroups: RowGroups,
	private val homeFilter: HomeFilter,
	private val personalRows: PersonalRows,
	mediathekRepository: MediathekRepository,
	private val settings: AppSettings
) : ViewModel() {

	private val loadedRows = MutableStateFlow(emptyList<CatalogRow>())
	private val country = MutableStateFlow<String?>(null)
	private val isLoading = MutableStateFlow(true)
	private val hasFailed = MutableStateFlow(false)
	private val isPhone = MutableStateFlow(false)
	private val _isRefreshing = MutableStateFlow(false)

	/** The user has asked for current rows. */
	val isRefreshing: StateFlow<Boolean> = _isRefreshing
	private var loadJob: Job? = null

	private val finishedIds = mediathekRepository.getStartedShows()
		.map { shows -> shows.filter { it.isFinished }.map { it.mediathekShow.apiId }.toSet() }

	private val content = combine(loadedRows, personalRows.rows, country, finishedIds, ::Content)
	private val choices = combine(settings.homeRows.value, settings.ownRows.value, settings.showsHero.value, ::Choices)

	val state: StateFlow<PageState> = combine(content, choices, isPhone, isLoading, hasFailed, ::toState)
		.flowOn(Dispatchers.Default)
		.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), PageState())

	/** Phones show the large image higher than wide, so other pictures are sharp enough. */
	fun setPhone(isPhone: Boolean) {
		this.isPhone.value = isPhone
	}

	/** Called whenever the page appears, the repository only asks the sources for expired rows. */
	fun load() = load(isRefresh = false)

	fun refresh() = load(isRefresh = true)

	private fun load(isRefresh: Boolean) {
		loadJob?.cancel()
		_isRefreshing.value = isRefresh
		loadJob = viewModelScope.launch {
			isLoading.value = true
			hasFailed.value = false

			catalogRepository.loadPage(page, isRefresh)
				.catch { error -> if (error is CatalogUnavailableException) hasFailed.value = true else throw error }
				.collect { loadedRows.value = it }

			isLoading.value = false
			_isRefreshing.value = false

			if (page == CatalogPage.Home) {
				country.value = catalogRepository.country(loadedRows.value)
				personalRows.update(joinRows(loadedRows.value.filterNot { it.isStage }, defaultRowOrder(rowGroups)))
			}
		}
	}

	private fun toState(content: Content, choices: Choices, isPhone: Boolean, isLoading: Boolean, hasFailed: Boolean): PageState {
		val rows = content.rows
		val areChannelsOff = rows.isEmpty() && !isLoading && !hasFailed

		if (page != CatalogPage.Home) {
			val joined = joinRows(rows, defaultRowOrder(rowGroups)).take(MAX_CATEGORY_ROWS)
			return PageState(joined, isLoading, areChannelsOff)
		}

		// the page for children has other rows and short shows, there only repetitions go
		val order = if (settings.isKids) choices.order else arrangedHome(choices.order, rowGroups, homeFilter.rules)
		val entries = order.visibleKeys(defaultHomeEntries(rowGroups, homeFilter.rules, choices.ownRows))
			.filter { isInSeason(it) }

		val visibleRows = content.personal.filter { it.group in entries } +
			joinRows(rows.filterNot { it.isStage }, entries)
		// a show stays in the first row it appears in, so the order of the user decides
		val orderedRows = visibleRows.sortedBy { entries.indexOf(it.group ?: CURRENT_TOPICS) }
		val cleanedRows = if (settings.isKids) {
			removeRepeatedShows(orderedRows)
		} else {
			homeFilter.clean(orderedRows, content.country).rows
		}

		val hero = if (!choices.showsHero) emptyList() else heroItems(
			rows, homeFilter, rowGroups,
			firstRow = cleanedRows.firstOrNull(),
			finishedIds = content.finishedIds,
			country = content.country,
			firstItem = state.value.heroItems.firstOrNull(),
			isPhone = isPhone
		)

		return PageState(
			rows = withoutHeroInFront(cleanedRows, hero),
			isLoading = isLoading,
			areChannelsOff = areChannelsOff,
			heroItems = hero,
			entries = entries,
			maximumRows = homeFilter.rules.maximumRows.takeIf { choices.order == EntryOrder() && !settings.isKids }
		)
	}
}

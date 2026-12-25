package com.yonn2222.zapp.ui.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleStartEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.yonn2222.zapp.R
import com.yonn2222.zapp.data.catalog.CURRENT_TOPICS
import com.yonn2222.zapp.data.catalog.CatalogItem
import com.yonn2222.zapp.data.catalog.CatalogPage
import com.yonn2222.zapp.data.catalog.HomeFilter
import com.yonn2222.zapp.data.catalog.JoinedRow
import com.yonn2222.zapp.data.library.KeptTitle
import com.yonn2222.zapp.data.library.MediathekShow
import com.yonn2222.zapp.data.library.PersistedMediathekShow
import com.yonn2222.zapp.data.settings.AppSettings
import com.yonn2222.zapp.data.settings.CONTINUE_WATCHING
import com.yonn2222.zapp.data.settings.LIVE_NOW
import com.yonn2222.zapp.data.settings.MY_LIST
import com.yonn2222.zapp.data.settings.YEAR_IN_REVIEW
import com.yonn2222.zapp.data.settings.limitedRows
import com.yonn2222.zapp.ui.collections.AddToCollectionPanel
import com.yonn2222.zapp.ui.collections.CollectionShowCard
import com.yonn2222.zapp.ui.components.CatalogRowSection
import com.yonn2222.zapp.ui.components.GlassButton
import com.yonn2222.zapp.ui.components.HeaderPage
import com.yonn2222.zapp.ui.components.LoadRowsAhead
import com.yonn2222.zapp.ui.components.PageRefresh
import com.yonn2222.zapp.ui.components.RowSection
import com.yonn2222.zapp.ui.components.headerSpace
import com.yonn2222.zapp.ui.components.pageMessage
import com.yonn2222.zapp.ui.components.pageStatus
import com.yonn2222.zapp.ui.library.LibrarySection
import com.yonn2222.zapp.ui.live.LiveNowRow
import com.yonn2222.zapp.ui.main.Destination
import com.yonn2222.zapp.ui.profiles.ProfileButton
import com.yonn2222.zapp.ui.settings.SettingsButton
import com.yonn2222.zapp.ui.television.CatalogStagePage
import com.yonn2222.zapp.ui.theme.KinoSpacing
import com.yonn2222.zapp.ui.theme.KinoType
import com.yonn2222.zapp.ui.theme.isTelevision
import com.yonn2222.zapp.ui.theme.isWideScreen
import com.yonn2222.zapp.ui.year.YearCard
import dev.chrisbanes.haze.rememberHazeState
import org.koin.androidx.compose.koinViewModel
import org.koin.compose.koinInject
import org.koin.core.parameter.parametersOf

private val FADE_DISTANCE = 24.dp

@Composable
fun HomeScreen(
	onItemClick: (CatalogItem) -> Unit,
	onPlayClick: (CatalogItem) -> Unit,
	onResumeClick: (PersistedMediathekShow) -> Unit,
	onCategoryClick: (CatalogPage) -> Unit,
	onShowAllClick: (JoinedRow) -> Unit,
	onCollectionClick: (String) -> Unit,
	onShowClick: (MediathekShow) -> Unit,
	onCustomizeClick: () -> Unit,
	onGenreClick: (group: String) -> Unit,
	onLibraryClick: (LibrarySection) -> Unit,
	onLiveClick: () -> Unit,
	onBroadcastersClick: () -> Unit,
	onSettingsClick: () -> Unit
) {
	val pageViewModel: PageViewModel = koinViewModel { parametersOf(CatalogPage.Home) }
	val homeViewModel: HomeViewModel = koinViewModel()
	val settings: AppSettings = koinInject()
	val homeFilter: HomeFilter = koinInject()

	val state by pageViewModel.state.collectAsStateWithLifecycle()
	val isRefreshing by pageViewModel.isRefreshing.collectAsStateWithLifecycle()
	val continueWatching by homeViewModel.continueWatching.collectAsStateWithLifecycle()
	val savedItems by homeViewModel.savedItems.collectAsStateWithLifecycle()
	val ownRows by homeViewModel.ownRows.collectAsStateWithLifecycle()
	val collectionRows by homeViewModel.collectionRows.collectAsStateWithLifecycle()
	val year by homeViewModel.year.collectAsStateWithLifecycle()
	// here and not beside the button, that one moves on with the large images
	var titleToAdd by remember { mutableStateOf<CatalogItem?>(null) }
	val showsHero by settings.showsHero.value.collectAsStateWithLifecycle()
	val changesHero by settings.changesHero.value.collectAsStateWithLifecycle()

	val listState = rememberLazyListState()
	val isTelevision = isTelevision()
	val heroImages = rememberHazeState()
	val bottomBar by settings.bottomBar.value.collectAsStateWithLifecycle()
	// the rail always has the live page, the bottom bar only if the user has not hidden it
	val showAllLive = onLiveClick.takeIf { isTelevision || Destination.Live.route !in bottomBar.hiddenKeys }
	var haveChipsFocus by remember { mutableStateOf(false) }
	// rows without content do not count
	val filledEntries = buildSet {
		if (year != null) add(YEAR_IN_REVIEW)
		if (continueWatching.isNotEmpty()) add(CONTINUE_WATCHING)
		if (savedItems.isNotEmpty()) add(MY_LIST)
		add(LIVE_NOW)
		ownRows.filterValues { it.isNotEmpty() }.keys.forEach { add(it.key) }
		addAll(collectionRows.keys)
	}
	val rowsByEntry = limitedRows(
		state.entries,
		state.rows.groupBy { it.group ?: CURRENT_TOPICS },
		filledEntries,
		state.maximumRows ?: Int.MAX_VALUE
	)

	val isPhone = !isWideScreen()
	SideEffect { pageViewModel.setPhone(isPhone) }

	LifecycleStartEffect(pageViewModel) {
		pageViewModel.load()
		onStopOrDispose { }
	}

	LoadRowsAhead(listState, state.rows)

	LaunchedEffect(haveChipsFocus) {
		// they are only visible at the top, a remote control comes back to them from below
		if (haveChipsFocus) listState.animateScrollToItem(0)
	}

	LaunchedEffect(state.isLoading) {
		// the rows of the broadcasters come first
		if (!state.isLoading) {
			homeViewModel.loadOwnRows()
		}
	}

	val rows: LazyListScope.() -> Unit = {
		if (state.entries.isEmpty() && !state.isLoading) {
			item { EverythingHidden() }
		} else if (state.areChannelsOff && !settings.isKids) {
			pageMessage(R.string.all_channels_off, R.string.broadcasters, onBroadcastersClick)
		} else if (state.rows.isEmpty() && continueWatching.isEmpty() && savedItems.isEmpty()) {
			pageStatus(state.isLoading, onRetryClick = pageViewModel::load)
		}

		state.entries.forEach { entry ->
			when (entry) {
				YEAR_IN_REVIEW -> year?.let { review -> item(key = entry) { YearCard(review) } }

				CONTINUE_WATCHING -> if (continueWatching.isNotEmpty()) {
					item(key = entry) {
						val showAll = { onLibraryClick(LibrarySection.ContinueWatching) }.takeIf { continueWatching.size > 1 }
						ContinueWatchingRow(continueWatching, onResumeClick, showAll)
					}
				}

				MY_LIST -> if (savedItems.isNotEmpty()) {
					item(key = entry) {
						val showAll = { onLibraryClick(LibrarySection.Saved) }.takeIf { savedItems.size > 1 }
						ItemsRow(stringResource(R.string.nav_my_list), savedItems, onItemClick, showsExpiry = true, onShowAllClick = showAll)
					}
				}

				LIVE_NOW -> item(key = entry) { LiveNowRow(showAllLive) }

				else -> {
					items(rowsByEntry[entry].orEmpty(), key = { it.key }) { row ->
						// the grid only knows the rows of the broadcasters
						val showAll = { onShowAllClick(row) }.takeIf { row.parts.isNotEmpty() }
						CatalogRowSection(row, onItemClick, showAll)
					}

					val ownRow = ownRows.keys.find { it.key == entry }
					val ownItems = ownRows[ownRow].orEmpty()
					if (ownRow != null && ownItems.isNotEmpty()) {
						item(key = entry) { ItemsRow(ownRow.title, ownItems, onItemClick) }
					}

					collectionRows[entry]?.let { collection ->
						item(key = entry) {
							RowSection(collection.name, onShowAllClick = { onCollectionClick(collection.id) }) {
								items(collection.sortedShows, key = { it.libraryId }) { show ->
									CollectionShowCard(show, collection, onItemClick, onShowClick)
								}
							}
						}
					}
				}
			}
		}

		if (!settings.isKids && state.rows.isNotEmpty()) {
			item(key = "genres") { GenreChips(homeFilter.rules.genres, onGenreClick) }
		}

		if (!settings.isKids) item {
			GlassButton(
				text = stringResource(R.string.customize_home),
				icon = R.drawable.lucide_sliders_horizontal,
				onClick = onCustomizeClick,
				modifier = (if (isTelevision) Modifier else Modifier.fillMaxWidth())
					.padding(horizontal = KinoSpacing.PageMargin)
					.padding(top = 32.dp)
			)
		}
	}

	if (isTelevision) {
		CatalogStagePage(
			item = state.heroItems.firstOrNull()?.takeIf { showsHero },
			isReady = !showsHero || state.heroItems.isNotEmpty() || !state.isLoading,
			listState = listState,
			onPlayClick = onPlayClick,
			onItemClick = onItemClick,
			rows = rows
		)
		return
	}

	HeaderPage(
		title = stringResource(categoryTitle(CatalogPage.Home)),
		startsBelowHeader = false,
		refreshPadding = 48.dp,
		refresh = PageRefresh(isRefreshing) {
			pageViewModel.refresh()
			homeViewModel.loadOwnRows(isRefresh = true)
		},
		listState = listState,
		action = {
			Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
				ProfileButton()
				if (!settings.isKids) {
					SettingsButton(onSettingsClick)
				}
			}
		}
	) {
		item {
			Box {
				if (showsHero) {
					if (state.isLoading && state.heroItems.isEmpty()) {
						HeroPlaceholder()
					}
					HeroPager(
						items = state.heroItems,
						savedIds = savedItems.map { it.libraryId }.toSet(),
						images = heroImages,
						// not while a panel asks about the visible title
						changesByItself = changesHero && titleToAdd == null,
						onItemClick = onItemClick,
						onPlayClick = onPlayClick,
						onSaveClick = homeViewModel::toggleSaved,
						onChooseCollection = { titleToAdd = it }
					)
				}
				if (settings.isKids) {
					// also without the large picture nothing starts below the header
					Spacer(Modifier.height(headerSpace()))
				} else {
					CategoryChips(
						behind = heroImages,
						onCategoryClick = onCategoryClick,
						modifier = Modifier
							.padding(top = headerSpace())
							.onFocusChanged { haveChipsFocus = it.hasFocus }
							// gone before the header would cut them off
							.graphicsLayer { alpha = 1 - listState.scrolledPixels / FADE_DISTANCE.toPx() }
					)
				}
			}
		}

		rows()
	}

	titleToAdd?.let { AddToCollectionPanel(KeptTitle.of(it), onDismiss = { titleToAdd = null }) }
}

@Composable
private fun EverythingHidden() {
	Text(
		text = stringResource(R.string.all_hidden),
		modifier = Modifier
			.fillMaxWidth()
			.padding(horizontal = 32.dp)
			.padding(top = 48.dp),
		style = KinoType.Facts,
		textAlign = TextAlign.Center
	)
}

private val LazyListState.scrolledPixels: Float
	get() = if (firstVisibleItemIndex == 0) firstVisibleItemScrollOffset.toFloat() else Float.MAX_VALUE

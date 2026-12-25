package com.yonn2222.zapp.ui.main

import android.net.Uri
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import com.yonn2222.zapp.data.catalog.CATEGORY_PAGES
import com.yonn2222.zapp.data.catalog.CatalogItem
import com.yonn2222.zapp.data.catalog.CatalogItemKind
import com.yonn2222.zapp.data.catalog.CatalogPage
import com.yonn2222.zapp.data.catalog.JoinedRow
import com.yonn2222.zapp.data.library.MediathekShow
import com.yonn2222.zapp.data.sharedGson
import com.yonn2222.zapp.ui.classic.ClassicDetailsScreen
import com.yonn2222.zapp.ui.classic.ClassicScreen
import com.yonn2222.zapp.ui.classic.CustomizeClassicScreen
import com.yonn2222.zapp.ui.collections.CollectionScreen
import com.yonn2222.zapp.ui.details.DetailsScreen
import com.yonn2222.zapp.ui.grid.GridScreen
import com.yonn2222.zapp.ui.history.HistoryScreen
import com.yonn2222.zapp.ui.history.StatisticsScreen
import com.yonn2222.zapp.ui.home.CategoryScreen
import com.yonn2222.zapp.ui.home.HomeScreen
import com.yonn2222.zapp.ui.library.LibraryScreen
import com.yonn2222.zapp.ui.library.LibrarySection
import com.yonn2222.zapp.ui.library.LibrarySectionScreen
import com.yonn2222.zapp.ui.live.LiveScreen
import com.yonn2222.zapp.ui.program.PROGRAM_ROUTE
import com.yonn2222.zapp.ui.program.ProgramScreen
import com.yonn2222.zapp.ui.search.CustomizeSearchScreen
import com.yonn2222.zapp.ui.search.SearchScreen
import com.yonn2222.zapp.ui.settings.SETTINGS_ROUTE
import com.yonn2222.zapp.ui.settings.SettingsPage
import com.yonn2222.zapp.ui.settings.settingsPages
import com.yonn2222.zapp.ui.television.RailPage
import com.yonn2222.zapp.ui.theme.isTelevision

private const val CATEGORY_ROUTE = "category"
private const val DETAILS_ROUTE = "details"
private const val GRID_ROUTE = "grid"
private const val GENRE_ROUTE = "genre"
const val CLASSIC_ROUTE = "classic"
private const val CLASSIC_DETAILS_ROUTE = "classic_details"
private const val LIBRARY_ROUTE = "library"
private const val HISTORY_ROUTE = "history"
private const val STATISTICS_ROUTE = "statistics"
private const val COLLECTION_ROUTE = "collection"

/** All pages. A kids profile has neither settings nor the classic mode. */
@Composable
fun MainNavHost(
	navController: NavHostController,
	startRoute: String,
	isKids: Boolean,
	isClassic: Boolean,
	playbackViewModel: PlaybackViewModel,
	modifier: Modifier
) {
	val openItem = remember(navController) {
		{ item: CatalogItem ->
			if (item.kind == CatalogItemKind.Live) {
				playbackViewModel.play(item)
			} else {
				navController.navigate(detailsRoute(item))
			}
		}
	}

	val pages: NavGraphBuilder.() -> Unit = {
		if (!isKids) {
			settingsPages(navController)
			classicPages(navController, playbackViewModel)
		}

		page(Destination.Home.route) {
			HomeScreen(
				onItemClick = openItem,
				onPlayClick = playbackViewModel::play,
				onResumeClick = playbackViewModel::resume,
				onCategoryClick = { page -> navController.navigate("$CATEGORY_ROUTE/$page") },
				onShowAllClick = { row -> navController.navigateToGrid(CatalogPage.Home, row) },
				onCollectionClick = { id -> navController.navigate("$COLLECTION_ROUTE/$id") },
				onShowClick = playbackViewModel::play,
				onCustomizeClick = { navController.navigate(SettingsPage.Home.route) },
				onGenreClick = { group -> navController.navigate("$GENRE_ROUTE/$group") },
				onLibraryClick = { section -> navController.navigate("$LIBRARY_ROUTE/$section") },
				onLiveClick = { navController.navigateTo(Destination.Live.route) },
				onBroadcastersClick = { navController.navigate(SettingsPage.Broadcasters.route) },
				onSettingsClick = { navController.navigate(SETTINGS_ROUTE) }
			)
		}

		page(Destination.Live.route) {
			LiveScreen(
				onProgramClick = { navController.navigate(PROGRAM_ROUTE) },
				onCustomizeClick = { navController.navigate(SettingsPage.Live.route) }
			)
		}
		page(PROGRAM_ROUTE) { ProgramScreen(navController::popBackStack) }
		// in the classic mode the search of the app is its list
		page(Destination.Search.route) {
			if (isClassic) ClassicPage(navController, playbackViewModel, onBackClick = null) else SearchScreen(
				onItemClick = openItem,
				onCategoryClick = { page -> navController.navigate("$CATEGORY_ROUTE/$page") },
				onGenreClick = { group -> navController.navigate("$GENRE_ROUTE/$group") },
				onClassicClick = { navController.navigate(CLASSIC_ROUTE) },
				onCustomizeClick = { navController.navigate(SettingsPage.Search.route) }
			)
		}
		page(Destination.MyList.route) {
			LibraryScreen(
				onItemClick = openItem,
				onPlayClick = playbackViewModel::play,
				onShowAllClick = { section -> navController.navigate("$LIBRARY_ROUTE/$section") },
				onCollectionClick = { id -> navController.navigate("$COLLECTION_ROUTE/$id") },
				onHistoryClick = { navController.navigate(HISTORY_ROUTE) },
				onStatisticsClick = { navController.navigate(STATISTICS_ROUTE) },
				onSettingsClick = { navController.navigate(SETTINGS_ROUTE) }
			)
		}
		page("$LIBRARY_ROUTE/{section}") { entry ->
			LibrarySectionScreen(
				section = LibrarySection.valueOf(entry.arguments!!.getString("section")!!),
				onItemClick = openItem,
				onPlayClick = playbackViewModel::play,
				onBackClick = navController::popBackStack
			)
		}

		page("$COLLECTION_ROUTE/{id}") { entry ->
			CollectionScreen(
				id = entry.arguments!!.getString("id")!!,
				onItemClick = openItem,
				onPlayClick = playbackViewModel::play,
				onBackClick = navController::popBackStack
			)
		}

		page(HISTORY_ROUTE) { HistoryScreen(playbackViewModel::play, navController::popBackStack) }
		page(STATISTICS_ROUTE) { StatisticsScreen(navController::popBackStack) }

		val category = @Composable { page: CatalogPage ->
			CategoryScreen(
				page = page,
				onItemClick = openItem,
				onPlayClick = playbackViewModel::play,
				onShowAllClick = { row -> navController.navigateToGrid(page, row) },
				onBroadcastersClick = { navController.navigate(SettingsPage.Broadcasters.route) },
				onBackClick = navController::popBackStack
			)
		}
		page("$CATEGORY_ROUTE/{page}") { entry -> category(CatalogPage.valueOf(entry.arguments!!.getString("page")!!)) }
		// the rail of televisions has each of them as a main page
		page(RailPage.Series.route) { category(CatalogPage.Series) }
		page(RailPage.Films.route) { category(CatalogPage.Films) }
		page(RailPage.Documentaries.route) { category(CatalogPage.Documentaries) }

		page("$GRID_ROUTE/{page}/{row}") { entry ->
			GridScreen(
				pages = listOf(CatalogPage.valueOf(entry.arguments!!.getString("page")!!)),
				rowKey = entry.arguments!!.getString("row")!!,
				onItemClick = openItem,
				onBackClick = navController::popBackStack
			)
		}
		page("$GENRE_ROUTE/{group}") { entry ->
			GridScreen(
				pages = CATEGORY_PAGES,
				rowKey = entry.arguments!!.getString("group")!!,
				onItemClick = openItem,
				onBackClick = navController::popBackStack
			)
		}

		page("$DETAILS_ROUTE/{item}") { entry ->
			val item = sharedGson.fromJson(entry.arguments!!.getString("item"), CatalogItem::class.java)
			DetailsScreen(
				item = item,
				onPlayClick = playbackViewModel::play,
				onItemClick = openItem,
				onBackClick = navController::popBackStack
			)
		}
	}

	if (isTelevision()) {
		// the focus can only be in one page
		NavHost(
			navController = navController,
			startDestination = startRoute,
			modifier = modifier,
			enterTransition = { EnterTransition.None },
			exitTransition = { ExitTransition.None },
			builder = pages
		)
	} else {
		NavHost(navController, startRoute, modifier, builder = pages)
	}
}

private fun NavGraphBuilder.classicPages(navController: NavHostController, playbackViewModel: PlaybackViewModel) {
	page(SettingsPage.Search.route) { CustomizeSearchScreen(navController::popBackStack) }
	page(SettingsPage.Classic.route) { CustomizeClassicScreen(navController::popBackStack) }
	page(CLASSIC_ROUTE) { ClassicPage(navController, playbackViewModel, onBackClick = navController::popBackStack) }
	page("$CLASSIC_DETAILS_ROUTE/{show}") { entry ->
		ClassicDetailsScreen(
			show = sharedGson.fromJson(entry.arguments!!.getString("show"), MediathekShow::class.java),
			onPlayClick = playbackViewModel::resume,
			onBackClick = navController::popBackStack
		)
	}
}

@Composable
private fun ClassicPage(navController: NavHostController, playbackViewModel: PlaybackViewModel, onBackClick: (() -> Unit)?) {
	ClassicScreen(
		onShowClick = { show ->
			navController.navigate("$CLASSIC_DETAILS_ROUTE/${Uri.encode(sharedGson.toJson(show))}")
		},
		onPlayClick = playbackViewModel::resume,
		onCustomizeClick = { navController.navigate(SettingsPage.Classic.route) },
		onBackClick = onBackClick
	)
}

fun detailsRoute(item: CatalogItem): String = "$DETAILS_ROUTE/${Uri.encode(sharedGson.toJson(item))}"

private fun NavHostController.navigateToGrid(page: CatalogPage, row: JoinedRow) {
	navigate("$GRID_ROUTE/$page/${Uri.encode(row.key)}")
}

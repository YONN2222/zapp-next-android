package com.yonn2222.zapp.ui.main

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.yonn2222.zapp.data.settings.AppSettings
import com.yonn2222.zapp.data.settings.StartPage
import com.yonn2222.zapp.data.usage.UsageNumbers
import com.yonn2222.zapp.ui.settings.BEGINS_WITH_CLASSIC_MODE
import com.yonn2222.zapp.ui.settings.SETTINGS_ROUTE
import com.yonn2222.zapp.ui.television.Rail
import com.yonn2222.zapp.ui.television.TelevisionFrame
import com.yonn2222.zapp.ui.theme.isTelevision
import com.yonn2222.zapp.ui.usage.UsageQuestion
import dev.chrisbanes.haze.hazeSource
import dev.chrisbanes.haze.rememberHazeState
import org.koin.compose.koinInject

/**
 * All screens with the floating bottom bar above them, on televisions with the rail beside them.
 *
 * @param requestedRoute page another part of the app wants to open, for example the player
 */
@Composable
fun MainScreen(
	playbackViewModel: PlaybackViewModel,
	requestedRoute: String?,
	onRouteOpened: () -> Unit,
	settings: AppSettings = koinInject(),
	usageNumbers: UsageNumbers = koinInject()
) {
	val navController = rememberNavController()
	val classicMode by settings.classicMode.value.collectAsState()
	val isClassic = classicMode && !settings.isKids
	val isTelevision = isTelevision()
	val startPage = rememberSaveable(isClassic) { startPage(settings, isClassic, isTelevision) }
	val bottomBar by settings.bottomBar.value.collectAsState()
	val currentRoute = navController.currentBackStackEntryAsState().value?.destination?.route
	val currentDestination = Destination.entries.find { it.route == currentRoute }

	// a details page belongs to the destination it was opened from
	var selectedDestination by rememberSaveable { mutableStateOf(startPage.destination ?: Destination.Search) }
	LaunchedEffect(currentDestination) {
		currentDestination?.let {
			selectedDestination = it
			if (!isClassic) settings.lastOpenedPage.set(it.startPage)
		}
	}
	LaunchedEffect(currentRoute) { currentRoute?.let(usageNumbers::countPage) }
	LaunchedEffect(requestedRoute) {
		if (requestedRoute != null) {
			navController.navigate(requestedRoute) { launchSingleTop = true }
			onRouteOpened()
		}
	}

	val contentBehindGlass = rememberHazeState()
	val startRoute = startPage.destination?.route ?: Destination.Home.route
	val rail = remember { Rail() }

	// The pages start anew with the other start page, the switch for it stays on the screen
	var shownIsClassic by rememberSaveable { mutableStateOf(isClassic) }
	LaunchedEffect(isClassic) {
		if (shownIsClassic != isClassic) {
			shownIsClassic = isClassic
			selectedDestination = startPage.destination ?: Destination.Home
			// for the rail they are a page of their own, for the bottom bar they belong to the start page
			if (isTelevision) navController.navigateTo(SETTINGS_ROUTE) else navController.navigate(SETTINGS_ROUTE)
			navController.getBackStackEntry(SETTINGS_ROUTE).savedStateHandle[BEGINS_WITH_CLASSIC_MODE] = true
		}
	}

	Box(Modifier.fillMaxSize()) {
		Box(
			Modifier
				.fillMaxSize()
				.hazeSource(contentBehindGlass)
		) {
			val pages = @Composable {
				MainNavHost(
					navController = navController,
					startRoute = startRoute,
					isKids = settings.isKids,
					isClassic = isClassic,
					playbackViewModel = playbackViewModel,
					modifier = Modifier.fillMaxSize()
				)
			}

			if (isTelevision) {
				TelevisionFrame(
					rail = rail,
					route = currentRoute,
					isKids = settings.isKids,
					isClassic = isClassic,
					onPageClick = { page ->
						if (page.route == currentRoute) rail.page.requestFocus() else navController.navigateTo(page.route)
					},
					content = pages
				)
			} else {
				pages()
				ShadeBehindBottomBar(Modifier.align(Alignment.BottomCenter))
			}
		}

		PlaybackStatus(playbackViewModel, contentBehindGlass, Modifier.align(Alignment.Center))

		if (!isTelevision) {
			BottomBar(
				destinations = bottomBar.visibleKeys(destinations(isClassic).map { it.route })
					.map { route -> Destination.entries.first { it.route == route } },
				selected = selectedDestination,
				onSelect = { destination ->
					if (destination == selectedDestination) {
						navController.popBackStack(destination.route, inclusive = false)
					} else {
						// it can come back with a details page, which does not tell its destination
						selectedDestination = destination
						navController.navigateTo(destination.route)
					}
				},
				behind = contentBehindGlass,
				modifier = Modifier.align(Alignment.BottomCenter)
			)
		}
	}

	if (!settings.isKids) {
		UsageQuestion()
	}
}

/** Calms the content at the edge of the bar and behind the navigation buttons of the system. */
@Composable
private fun ShadeBehindBottomBar(modifier: Modifier) {
	Spacer(
		modifier
			.fillMaxWidth()
			.height(130.dp)
			.background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.7f))))
	)
}

/** The page to start with, which never is [StartPage.LastOpened]. */
private fun startPage(settings: AppSettings, isClassic: Boolean, isTelevision: Boolean): StartPage {
	// the rail always has all places
	if (isClassic) return if (isTelevision) StartPage.Live else classicStartPage(settings.bottomBar.value.value)

	val chosenPage = settings.startPage.value.value
	return if (chosenPage == StartPage.LastOpened) settings.lastOpenedPage.value.value else chosenPage
}

/** Like a tap on the bottom bar. */
fun NavHostController.navigateTo(route: String) {
	navigate(route) {
		popUpTo(graph.findStartDestination().id) { saveState = true }
		launchSingleTop = true
		restoreState = true
	}
}

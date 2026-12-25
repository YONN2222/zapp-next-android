package com.yonn2222.zapp.ui.main

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import com.yonn2222.zapp.R
import com.yonn2222.zapp.data.settings.EntryOrder
import com.yonn2222.zapp.data.settings.StartPage

/** Main destinations in the order of the bottom bar. */
enum class Destination(
	val route: String,
	@StringRes val label: Int,
	@DrawableRes val icon: Int
) {
	Home("home", R.string.nav_home, R.drawable.lucide_house),
	Live("live", R.string.nav_live, R.drawable.lucide_tv),
	Search("search", R.string.nav_search, R.drawable.lucide_search),
	MyList("my_list", R.string.nav_my_list, R.drawable.lucide_bookmark)
}

/** The places of the bottom bar and of the rail on televisions. The classic mode has no home. */
fun destinations(isClassic: Boolean): List<Destination> =
	if (isClassic) Destination.entries - Destination.Home else Destination.entries

/** Live, or the first place that is left if the user has hidden it. */
fun classicStartPage(bottomBar: EntryOrder): StartPage {
	val routes = bottomBar.visibleKeys(destinations(isClassic = true).map { it.route })
	val firstPage = Destination.entries.find { it.route == routes.firstOrNull() }

	return if (Destination.Live.route in routes || firstPage == null) StartPage.Live else firstPage.startPage
}

val Destination.startPage: StartPage
	get() = StartPage.valueOf(name)

/** Null for the pages that are not part of the bottom bar. */
val StartPage.destination: Destination?
	get() = Destination.entries.find { it.name == name }

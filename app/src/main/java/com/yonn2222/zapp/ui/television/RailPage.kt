package com.yonn2222.zapp.ui.television

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import com.yonn2222.zapp.R
import com.yonn2222.zapp.ui.main.Destination
import com.yonn2222.zapp.ui.main.destinations
import com.yonn2222.zapp.ui.settings.SETTINGS_ROUTE

/** Pages of the rail in their order, the settings stand apart at its end. */
enum class RailPage(val route: String, @StringRes val label: Int, @DrawableRes val icon: Int) {
	Search(Destination.Search.route, Destination.Search.label, Destination.Search.icon),
	Home(Destination.Home.route, Destination.Home.label, Destination.Home.icon),
	Live(Destination.Live.route, Destination.Live.label, Destination.Live.icon),
	Series("series", R.string.category_series, R.drawable.lucide_gallery_vertical_end),
	Films("films", R.string.category_films, R.drawable.lucide_film),
	Documentaries("documentaries", R.string.category_documentaries, R.drawable.lucide_globe),
	MyList(Destination.MyList.route, Destination.MyList.label, Destination.MyList.icon),
	Settings(SETTINGS_ROUTE, R.string.settings, R.drawable.lucide_settings_2)
}

/**
 * A kids profile has neither categories nor settings. The classic mode shows the same places as the
 * bottom bar of phones, and the settings.
 */
fun railPages(isKids: Boolean, isClassic: Boolean): List<RailPage> {
	val places = destinations(isClassic).map { it.route }

	return RailPage.entries.filter { page ->
		when {
			page == RailPage.Settings -> !isKids
			isClassic || isKids -> page.route in places
			else -> true
		}
	}
}

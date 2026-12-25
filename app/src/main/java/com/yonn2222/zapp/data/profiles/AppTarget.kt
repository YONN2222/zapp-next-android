package com.yonn2222.zapp.data.profiles

/** What a notification or another part of the app wants to open. */
sealed interface AppTarget {

	/** @param route of the navigation */
	data class Page(val route: String) : AppTarget

	/** @param libraryId of a series the profile follows */
	data class Series(val libraryId: String) : AppTarget

	/** @param libraryId of a video that ends soon */
	data class Expiring(val libraryId: String) : AppTarget

	/** Goes on playing. @param libraryId of a video the profile has started */
	data class Started(val libraryId: String) : AppTarget

	/** Plays a live channel. */
	data class Channel(val id: String) : AppTarget
}

package com.yonn2222.zapp.data.settings

const val RECENT_SEARCHES = "recent_searches"
const val CATEGORIES = "categories"
const val GENRES = "genres"
const val CLASSIC_MODE = "classic_mode"

/** What the search shows as long as nothing is entered, in the default order. */
val defaultSearchSections = listOf(RECENT_SEARCHES, CATEGORIES, GENRES, CLASSIC_MODE)

package com.yonn2222.zapp.data.catalog

enum class CatalogPage {
	Home,
	Series,
	Films,
	Documentaries,

	/** The only page of a kids profile. */
	Kids
}

val CATEGORY_PAGES = listOf(CatalogPage.Series, CatalogPage.Films, CatalogPage.Documentaries)

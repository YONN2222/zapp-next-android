package com.yonn2222.zapp.data.library

import com.yonn2222.zapp.data.catalog.Broadcaster
import com.yonn2222.zapp.data.catalog.CatalogItem
import com.yonn2222.zapp.data.catalog.CatalogItemKind
import org.joda.time.DateTime
import org.junit.Assert.assertEquals
import org.junit.Test

class SavedTitleTest {

	@Test
	fun videoSavedInTheCatalogAndInTheClassicSearchIsListedOnce() {
		val film = CatalogItem("film", Broadcaster.Ard, CatalogItemKind.Video, "Film")
		val classicFilm = show("1", websiteUrl = "https://www.ardmediathek.de/video/film")
		val fromCatalog = savedTitle(film.libraryId, item = film)
		val fromClassicSearch = savedTitle("1", show = classicFilm)
		val ofUnknownWebsite = savedTitle("2", show = show("2", websiteUrl = "https://example.com/film"))

		assertEquals(
			listOf(fromCatalog, ofUnknownWebsite),
			withoutCopies(listOf(fromClassicSearch, ofUnknownWebsite, fromCatalog))
		)
	}

	private fun show(id: String, websiteUrl: String) = MediathekShow(
		apiId = id,
		title = "Film",
		channel = "ARD",
		videoUrl = "https://example.com/film.mp4",
		websiteUrl = websiteUrl
	)

	private fun savedTitle(libraryId: String, item: CatalogItem? = null, show: MediathekShow? = null) =
		SavedTitle("first", libraryId, DateTime(0), position = 0, item = item, show = show)
}

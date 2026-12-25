package com.yonn2222.zapp.data.catalog.arte

import com.google.gson.Gson
import com.yonn2222.zapp.data.catalog.CatalogItemKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

fun <T> readFixture(name: String, type: Class<T>): T {
	val stream = type.classLoader!!.getResourceAsStream("catalog/arte/$name")!!
	return stream.reader().use { Gson().fromJson(it, type) }
}

private fun teaser(
	id: String? = "1",
	kind: String = "SHOW",
	isCollection: Boolean = false,
	subtitle: String? = null,
	episode: Int? = null
) = ArteTeaser(
	programId = id,
	kind = ArteKind(kind, isCollection),
	title = "Title $id",
	subtitle = subtitle,
	shortDescription = null,
	mainImage = ArteImage("https://img/__SIZE__?type=TEXT"),
	duration = null,
	ageRating = null,
	availability = null,
	episodeInfo = episode?.let { ArteEpisodeInfo(it) },
	geoblocking = null
)

private fun zone(code: String, template: String, vararg teasers: ArteTeaser) =
	ArteZone(code, "Row $code", ArteDisplayOptions(template), ArteContent(teasers.toList(), null))

class ArteCatalogMappingTest {

	@Test
	fun linkZonesOfTheHomePageAreSkipped() {
		val rows = toRows(readFixture("arte-page-home.json", ArtePage::class.java))

		assertEquals(listOf("series"), rows.map { it.id })
		val item = rows.first().items.first()
		assertEquals("RC-028049", item.id)
		assertEquals(CatalogItemKind.Series, item.kind)
		assertEquals(
			"https://api-cdn.arte.tv/img/v2/image/aQ3kTLTPxrjdUwga8smQQU/768x432?type=TEXT",
			item.landscapeImageUrl
		)
		assertEquals(
			"https://api-cdn.arte.tv/img/v2/image/aQ3kTLTPxrjdUwga8smQQU/300x450?type=TEXT",
			item.portraitImageUrl
		)
	}

	@Test
	fun unusableZonesAreSkippedAndOnlyPortraitRowsHavePortraits() {
		val zones = listOf(
			zone("top", "slider-square", teaser()),
			zone("event", "event-textOnRightSide", teaser()),
			zone("newsletter", "single-newsletter", teaser()),
			zone("favorites", "horizontal-landscape", teaser()),
			zone("empty", "horizontal-portrait"),
			zone("landscape", "horizontal-landscape", teaser())
		)

		val rows = toRows(ArtePage(zones))

		assertEquals(listOf("landscape"), rows.map { it.id })
		assertNull(rows.first().items.first().portraitImageUrl)
	}

	@Test
	fun linksClipsTrailersAndIncompleteTeasersAreDropped() {
		assertNull(toItem(teaser(kind = "EXTERNAL"), withPortrait = false))
		assertNull(toItem(teaser(kind = "CLIP"), withPortrait = false))
		assertNull(toItem(teaser(kind = "TRAILER"), withPortrait = false))
		assertNull(toItem(teaser(id = null), withPortrait = false))
		assertNull(toItem(teaser(kind = "TV_SERIES"), withPortrait = false))
		assertEquals(
			CatalogItemKind.Series,
			toItem(teaser(kind = "MAGAZINE", isCollection = true), withPortrait = false)?.kind
		)
	}

	@Test
	fun seasonsAreTheSubcollectionsOfACollection() {
		val videos = zone("collection_videos_RC", "horizontal-landscape", teaser())
		val season = zone("collection_subcollection_RC_1", "horizontal-landscape", teaser())
		val clips = zone("collection_subcollection_RC_2", "horizontal-landscape", teaser(kind = "MANUAL_CLIP"))
		val upcoming = zone("collection_upcoming_RC", "horizontal-landscape", teaser())

		assertEquals(listOf(season), seasonZones(ArtePage(listOf(videos, season, clips, upcoming))))
		assertEquals(listOf(videos), seasonZones(ArtePage(listOf(videos, clips, upcoming))))
	}

	@Test
	fun headerOfACollectionIsFound() {
		val collection = readFixture("arte-collection-seasons.json", ArtePage::class.java)

		assertEquals("Mord im Mittsommer", collectionHeader(collection)?.title)
	}

	@Test
	fun episodesAreSortedByNumberAndNamedByTheirSubtitle() {
		val teasers = listOf(
			teaser(id = "extra", subtitle = "Film by someone"),
			teaser(id = "second", subtitle = "Second", episode = 2),
			teaser(id = "clip", kind = "CLIP"),
			teaser(id = "first", subtitle = "First", episode = 1)
		)

		val content = ArteContent(teasers, pagination = null)
		val onlyPage = toEpisodePage("Season", content, isFirstPage = true).episodes
		val lastPage = toEpisodePage("Season", content, isFirstPage = false).episodes

		assertEquals(listOf("First", "Second", "Title extra"), onlyPage.map { it.item.title })
		assertEquals(listOf(1, 2, null), onlyPage.map { it.number })
		// must not be sorted without the pages before it
		assertEquals(listOf("Title extra", "Second", "First"), lastPage.map { it.item.title })
	}
}

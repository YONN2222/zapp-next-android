package com.yonn2222.zapp.data.catalog.zdf

import com.yonn2222.zapp.data.catalog.CatalogItemKind
import java.io.IOException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Test

class ZdfMappingTest {

	@Test
	fun homeKeepsOnlyRowsAndTeasersTheAppCanOpen() {
		val rows = graphQlFixture("home", "curatedCollectionByCanonical", ZdfHome::class.java).toRows()

		// the first cluster of the fixture only has a collection page and dynamic teasers
		assertEquals(listOf("Top-Serien zum Streamen"), rows.map { it.title })
		assertEquals("der-herr-der-ringe-die-ringe-der-macht-100", rows[0].items[0].id)
		assertEquals(CatalogItemKind.Series, rows[0].items[0].kind)
		assertNull(rows[0].items[0].portraitImageUrl)
		assertNull(rows[0].items[0].detailsUrl)
	}

	@Test
	fun filmPlaysItsVideo() {
		val items = graphQlFixture("search", "searchDocuments", ZdfSearch::class.java)
			.toSearchPage().results.map { it.item }

		assertEquals(listOf("das-traumschiff-104", "phoenix-traumschiffe-des-sozialismus-100"), items.map { it.id })
		assertEquals(CatalogItemKind.Video, items[1].kind)
		assertEquals(919, items[1].durationSeconds)
	}

	@Test
	fun searchLeavesOutArdAndArte() {
		val search = parseGraphQlData(
			"""{"data":{"searchDocuments":{"results":[
				{"item":{"__typename":"SeasonSeriesSmartCollection","canonical":"a","title":"A","contentOwner":{"title":"ARD"}}},
				{"item":{"__typename":"SeasonSeriesSmartCollection","canonical":"b","title":"B","contentOwner":{"title":"ARTE"}}},
				{"item":{"__typename":"SeasonSeriesSmartCollection","canonical":"c","title":"C","contentOwner":{"title":"3sat"}}},
				{"item":{"__typename":"DynamicTeaser"}},
				{"item":{"__typename":"SeasonSeriesSmartCollection","title":"no canonical"}},
				{"item":null}, null
			]}}}""",
			"searchDocuments",
			ZdfSearch::class.java
		)

		val item = search.toSearchPage().results.single().item
		assertEquals("c", item.id)
		assertEquals("3sat", item.channel)
	}

	@Test
	fun episodesAreAscendingAndExtraVersionsAreLeftOut() {
		fun video(canonical: String, number: Int?, date: String, title: String = canonical) =
			parseGraphQlData(
				"""{"data":{"v":{"canonical":"$canonical","title":"$title",
					"editorialDate":"$date","episodeInfo":{"episodeNumber":$number}}}}""",
				"v",
				ZdfVideo::class.java
			)

		val numbered = listOf(
			video("two", 2, "2026-01-01T00:00:00Z"),
			video("one", 1, "2026-02-01T00:00:00Z"),
			video("signed", 1, "2026-02-01T00:00:00Z", "One (mit Gebärdensprache)")
		)
		val dated = listOf(video("new", null, "2026-02-01T00:00:00Z"), video("old", null, "2026-01-01T00:00:00Z"))

		assertEquals(setOf("one", "two"), toEpisodes(numbered).map { it.item.id }.toSet())
		assertEquals(listOf("new", "old"), toEpisodes(dated).map { it.item.id })
	}

	@Test
	fun errorsWithoutDataAreAFailure() {
		for (json in listOf("""{"errors":[{"message":"x"}]}""", """{"data":{"videoByCanonical":null}}""")) {
			assertThrows(IOException::class.java) {
				parseGraphQlData(json, "videoByCanonical", ZdfVideo::class.java)
			}
		}
	}
}

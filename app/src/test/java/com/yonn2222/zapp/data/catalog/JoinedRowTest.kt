package com.yonn2222.zapp.data.catalog

import org.junit.Assert.assertEquals
import org.junit.Test

class JoinedRowTest {

	private val order = defaultRowOrder(testRowGroups)

	@Test
	fun groupTakesItemsOfAllBroadcastersInTurns() {
		val rows = joinRows(
			listOf(
				row("Crime und spannende Serien", items("a", "b", source = Broadcaster.Ard)),
				row("Packende Krimis", items("c", "d", source = Broadcaster.Zdf)),
				row("Krimi und Thriller", items("e", source = Broadcaster.Arte))
			),
			order
		)

		assertEquals(listOf("crime"), rows.map { it.key })
		assertEquals(listOf("ard:a", "zdf:c", "arte:e", "ard:b", "zdf:d"), rows.single().ids())
	}

	@Test
	fun rowsFollowTheOrderAndUnknownOnesComeAfterTheDocumentaries() {
		val rows = joinRows(
			listOf(
				row("James Bond 007 | Alle Filme", items("a", "b", "c")),
				row("Kultur", items("a", "b", "c")),
				row("Westend Girl | Thriller-Drama-Serie", items("a", "b", "c")),
				row("Dokus, die Sie nicht verpassen sollten", items("a", "b", "c"))
			),
			order
		)

		assertEquals(
			listOf("top_docs", "current_topics:james bond 007", "current_topics:westend girl", "culture"),
			rows.map { it.key }
		)
		assertEquals("James Bond 007", rows[1].title)
	}

	@Test
	fun unknownRowsWithTheSameTitleAreJoined() {
		val rows = joinRows(
			listOf(
				row("Olympia", items("a", "b", source = Broadcaster.Ard)),
				row("olympia | Alles live", items("c", source = Broadcaster.Zdf))
			),
			order
		)

		assertEquals(listOf("ard:a", "zdf:c", "ard:b"), rows.single().ids())
	}

	@Test
	fun shortRowsAndRowsOutsideOfTheOrderAreLeftOut() {
		val rows = listOf(row("Drama", items("a", "b")), row("Kultur", items("a", "b", "c")))

		assertEquals(listOf("culture"), joinRows(rows, order).map { it.key })
		assertEquals(emptyList<String>(), joinRows(rows, order - "culture").map { it.key })
	}

	@Test
	fun seriesOfTwoBroadcastersCountsOnceAndTheMakerWins() {
		val copy = series("SOKO Wismar", Broadcaster.Ard, channel = "ZDF")
		val original = series("soko wismar ", Broadcaster.Zdf, channel = "ZDF")
		val other = series("Charité", Broadcaster.Ard, channel = "ARD")

		assertEquals(listOf(original, other), withoutCopies(listOf(copy, other, original)))
		assertEquals(listOf(original), withoutCopies(listOf(original, copy)))
	}

	@Test
	fun filmsWithTheSameTitleNeedTheSameLength() {
		val zdf = film("Anna Karenina", Broadcaster.Zdf, durationSeconds = 7000)
		val sameFilm = film("Anna Karenina", Broadcaster.Arte, durationSeconds = 7060)
		val otherFilm = film("Anna Karenina", Broadcaster.Arte, durationSeconds = 7061)
		val unknownLength = film("Anna Karenina", Broadcaster.Arte, durationSeconds = null)

		assertEquals(listOf(zdf), withoutCopies(listOf(zdf, sameFilm)))
		assertEquals(listOf(zdf, otherFilm), withoutCopies(listOf(zdf, otherFilm)))
		assertEquals(listOf(zdf, unknownLength), withoutCopies(listOf(zdf, unknownLength)))
	}

	@Test
	fun editionsOfTheNewsStay() {
		val editions = listOf("a", "b").map { film("tagesschau", Broadcaster.Ard, 900).copy(id = it) }

		assertEquals(editions, withoutCopies(editions))
	}

	@Test
	fun showStaysOnlyInTheUpperRow() {
		val rows = removeRepeatedShows(
			joinRows(
				listOf(
					row("Geschichte", items("a", "b", "c", "d")),
					row("Drama", items("a", "e", "f")),
					row("Kultur", items("b", "c", "g"))
				),
				order
			)
		)

		assertEquals(listOf("drama", "history"), rows.map { it.key })
		assertEquals(listOf(listOf("ard:a", "ard:e", "ard:f"), listOf("ard:b", "ard:c", "ard:d")), rows.map { it.ids() })
	}

	private fun JoinedRow.ids() = items.map { it.libraryId }

	private fun row(title: String, items: List<CatalogItem>) =
		CatalogRow(title, title, items, group = testRowGroups.groupOf(title, ""))

	private fun items(vararg ids: String, source: Broadcaster = Broadcaster.Ard) =
		ids.map { CatalogItem(it, source, CatalogItemKind.Video, "Title $it") }

	private fun series(title: String, source: Broadcaster, channel: String) =
		CatalogItem(title, source, CatalogItemKind.Series, title, channel = channel)

	private fun film(title: String, source: Broadcaster, durationSeconds: Int?) =
		CatalogItem(title, source, CatalogItemKind.Video, title, durationSeconds = durationSeconds)
}

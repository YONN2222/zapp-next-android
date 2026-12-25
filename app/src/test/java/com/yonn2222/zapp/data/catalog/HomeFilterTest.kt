package com.yonn2222.zapp.data.catalog

import com.google.gson.Gson
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** The cases are the start pages of all broadcasters of 24 December 2026. iOS tests with the same file. */
private class Cases(val rows: List<Row>, val expected: List<Expected>, val removed: List<Removed>) {
	class Row(val key: String, val items: List<Item>)
	class Item(val id: String, val source: String, val kind: String, val title: String, val showTitle: String?, val seconds: Int?)
	class Expected(val key: String, val isShown: Boolean, val onlyFrom: String?, val ids: List<String>?)
	class Removed(val row: String, val title: String, val reason: HomeRemoval)
}

private fun broadcaster(key: String) = Broadcaster.entries.first { it.key == key }

class HomeFilterTest {

	private val filter = testHomeFilter

	@Test
	fun realStartPagesAreCleanedLikeOnIos() {
		val cases = Gson().fromJson(catalogCases(), Cases::class.java)
		val rows = cases.rows.map { row ->
			row(row.key, row.items.map { item ->
				CatalogItem(
					item.id, broadcaster(item.source), CatalogItemKind.entries.first { it.name.equals(item.kind, ignoreCase = true) },
					item.title, subtitle = item.showTitle, durationSeconds = item.seconds
				)
			})
		}

		val result = filter.clean(rows)

		assertEquals(cases.expected.filter { it.isShown }.map { it.key }, result.rows.map { it.group })
		cases.expected.filter { it.isShown }.forEach { expected ->
			val row = result.rows.first { it.group == expected.key }
			assertEquals(expected.key, expected.ids, row.items.map { it.libraryId })
			assertEquals(expected.key, expected.onlyFrom, row.onlyFrom?.key)
		}
		assertEquals(
			cases.removed.map { RemovedTitle(it.row, it.title, it.reason) },
			result.removed
		)
	}

	@Test
	fun junkIsRecognisedByItsTitle() {
		val cases = mapOf(
			"Tatort | Trailer" to HomeRemoval.preview, "Vorschau: Die neue Staffel" to HomeRemoval.preview, "Brainteaser" to null,
			"Tagesschau vom 23.12.2026: Hauptausgabe" to HomeRemoval.edition, "heute journal vom 23. Dezember 2026" to HomeRemoval.edition,
			"Der Mann vom 3. Stock" to null, "Die besten Videos aus der ARD Mediathek" to HomeRemoval.promotion
		)

		cases.forEach { (title, reason) -> assertEquals(title, reason, filter.reasonAgainst(item(title))) }
	}

	@Test
	fun rowsOnlyHoldWhatTheirNameSays() {
		assertEquals(HomeRemoval.short, filter.reasonAgainst(item("Kurz", minutes = 9)))
		assertEquals(HomeRemoval.short, filter.reasonAgainst(item("Kurzfilm", minutes = 45), "top_films"))
		assertEquals(HomeRemoval.kind, filter.reasonAgainst(item("Serie", kind = CatalogItemKind.Series, minutes = null), "top_films"))
		assertEquals(HomeRemoval.kind, filter.reasonAgainst(item("Film"), "top_series"))
		// phoenix does not say how long its documentaries are
		assertEquals(null, filter.reasonAgainst(item("Doku", Broadcaster.Phoenix, minutes = null), "top_docs"))
		assertEquals(HomeRemoval.live, filter.reasonAgainst(item("Livestream", kind = CatalogItemKind.Live)))
		val abroad = item("Nur in Österreich", Broadcaster.Orf).copy(countryLimit = CountryLimit(setOf("AT")))
		assertEquals(HomeRemoval.blocked, filter.reasonAgainst(abroad, country = "DE"))
		assertEquals(null, filter.reasonAgainst(abroad, country = "AT"))
	}

	@Test
	fun aRowOfOneBroadcasterSaysSoAndPopularIsLeftOut() {
		val items = (1..6).map { item("Film ${it}a", Broadcaster.Srf) }

		val result = filter.clean(listOf(row("popular", items), row("new", items))).rows

		// the hidden row has not taken its shows away
		assertEquals(listOf("new"), result.map { it.group })
		assertEquals(Broadcaster.Srf, result.single().onlyFrom)
		assertEquals(6, result.single().items.size)
	}

	@Test
	fun onlyTwoTopicsStandOnHomeAndTheOthersTakeNothingAway() {
		fun topic(name: String) = JoinedRow(null, name, (1..5).map { item("$name $it") }, parts = emptyList())
		val third = topic("C")
		val rows = listOf(topic("A"), topic("B"), third, row("christmas", third.items))

		val result = filter.clean(rows).rows

		assertEquals(listOf("A", "B", "christmas"), result.map { it.group ?: it.title })
		assertEquals(third.items, result.last().items)
	}

	@Test
	fun broadcastersTakeTurnsAndSmallRowsAreLeftOut() {
		val mixed = (1..4).map { item("ARD ${it}a") } + (1..3).map { item("ARTE ${it}a", Broadcaster.Arte) }
		val ard = Broadcaster.Ard
		val arte = Broadcaster.Arte

		val row = filter.clean(listOf(row("new", mixed))).rows.single()

		assertEquals(listOf(ard, arte, ard, arte, ard, arte, ard), row.items.map { it.source })
		assertTrue(filter.clean(listOf(row("christmas", mixed.take(4)))).rows.isEmpty())
	}

	@Test
	fun newOpensWithFilmsAndNeverWithDw() {
		val items = listOf(
			item("Clip der Woche", Broadcaster.Dw, minutes = 95), item("Kurze Doku", Broadcaster.Arte, minutes = 45),
			item("Langer Film", Broadcaster.Arte), item("Serie", Broadcaster.Srf, CatalogItemKind.Series, minutes = null),
			item("Magazin", Broadcaster.Srf, minutes = 30)
		)

		val titles = filter.clean(listOf(row("new", items))).rows.single().items.map { it.title }

		assertEquals(listOf("Serie", "Langer Film", "Kurze Doku", "Clip der Woche", "Magazin"), titles)
	}

	@Test
	fun theSameShowIsOnlyThereOnce() {
		assertEquals(showName("Inside High Society (Staffel 1, Folge 2)"), showName("Inside High Society – Die Reichen"))
		assertEquals("1", showName("(1)"))
		val episode = item("Der Fall", minutes = 45).copy(subtitle = "Charité")
		val series = item("Charité", kind = CatalogItemKind.Series, minutes = null)
		val shows = listOf(series, episode, item("Kobra (1)"), item("Kobra (2)")) + (1..5).map { item("Titel ${it}a", Broadcaster.Arte) }

		val removed = filter.clean(listOf(row("christmas", shows))).removed

		assertEquals(listOf("Der Fall", "Kobra (2)"), removed.map { it.title })
	}

	private fun catalogCases() = checkNotNull(javaClass.getResource("/home/home-cases.json")).readText()

	private fun item(
		title: String,
		source: Broadcaster = Broadcaster.Ard,
		kind: CatalogItemKind = CatalogItemKind.Video,
		minutes: Int? = 90
	) = CatalogItem(title, source, kind, title, durationSeconds = minutes?.let { it * 60 })

	private fun row(group: String, items: List<CatalogItem>) = JoinedRow(group, group, items, parts = emptyList())
}

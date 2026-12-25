package com.yonn2222.zapp.data.personal

import com.google.gson.Gson
import com.yonn2222.zapp.data.catalog.Broadcaster
import com.yonn2222.zapp.data.catalog.CatalogItem
import com.yonn2222.zapp.data.catalog.CatalogItemKind
import com.yonn2222.zapp.data.catalog.JoinedRow
import com.yonn2222.zapp.data.catalog.testRowGroups
import org.joda.time.DateTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** The same examples as on iOS, the file must stay identical. */
class ForYouTest {

	private class Example(val name: String, val shows: List<Show>, val rows: List<Row>, val expected: List<String>)

	private class Show(val id: String, val group: String?, val share: Double?, val daysAgo: Double, val title: String?, val kind: String?)

	private class Row(val id: String, val items: List<Item>)

	private class Item(val id: String, val title: String?, val kind: String?)

	private val now = DateTime(2026, 12, 24, 20, 0)

	@Test
	fun sharedExamples() {
		val json = javaClass.getResourceAsStream("/for-you.json")!!.reader().readText()
		val examples = Gson().fromJson(json, Array<Example>::class.java)

		assertTrue(examples.size >= 10)
		examples.forEach { example ->
			val rows = example.rows.map { row ->
				JoinedRow(row.id, row.id, row.items.map(::item), parts = emptyList())
			}
			val shows = example.shows.map { show ->
				UserShow(
					showId = show.id,
					title = show.title ?: show.id,
					kind = kind(show.kind),
					group = show.group,
					date = now.minus((show.daysAgo * 86_400_000).toLong()),
					watchedShare = show.share
				)
			}

			val chosen = chooseForYou(rows, shows, testRowGroups, now)

			assertEquals(example.name, example.expected, chosen.map { it.libraryId })
		}
	}

	private fun kind(name: String?) = CatalogItemKind.entries.find { it.name.equals(name ?: "series", ignoreCase = true) }!!

	private fun item(item: Item): CatalogItem {
		val (source, id) = item.id.split(":")

		return CatalogItem(id, Broadcaster.entries.first { it.key == source }, kind(item.kind), item.title ?: item.id)
	}
}

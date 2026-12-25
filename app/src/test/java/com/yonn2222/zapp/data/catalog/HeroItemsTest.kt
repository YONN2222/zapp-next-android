package com.yonn2222.zapp.data.catalog

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class HeroItemsTest {

	@Test
	fun broadcastersTakeTurnsWithThreeTitlesAtMost() {
		val rows = listOf(Broadcaster.Ard, Broadcaster.Zdf).map { source ->
			stage((1..4).map { item("${source.key}$it", source) })
		}

		assertEquals(listOf("ard:ard1", "zdf:zdf1", "ard:ard2", "zdf:zdf2", "ard:ard3"), ids(rows))
	}

	@Test
	fun stageAndPostersComeFirst() {
		val rows = listOf(
			CatalogRow("1", "Row", listOf(item("a"), item("b"), item("c"))),
			stage(listOf(item("d"), item("e", hasPoster = true)))
		)

		assertEquals(listOf("ard:e", "ard:d", "ard:a"), ids(rows))
	}

	@Test
	fun nothingOfTheFirstRowAndNothingFinished() {
		val rows = listOf(
			CatalogRow("1", "Neu online", listOf(item("a"), item("b"), item("c")), group = "new"),
			stage(listOf(item("a"), item("d"), item("e")))
		)
		val firstRow = JoinedRow("new", "Neu", listOf(item("a")), parts = emptyList())

		val hero = heroItems(rows, testHomeFilter, testRowGroups, firstRow, finishedIds = setOf("ard:d"))

		assertEquals(listOf("ard:e"), hero.map { it.libraryId })
	}

	@Test
	fun onlySeriesAndLongVideosAreLarge() {
		val live = item("live").copy(kind = CatalogItemKind.Live)
		val row = stage(
			listOf(
				live,
				item("short").copy(durationSeconds = 59 * 60),
				item("unknown").copy(durationSeconds = null),
				item("series").copy(kind = CatalogItemKind.Series, durationSeconds = null),
				item("film"),
				item("film")
			)
		)

		assertEquals(listOf("ard:series", "ard:film"), ids(listOf(row)))
	}

	@Test
	fun theHeroDoesNotOpenARowToo() {
		val items = listOf(item("a"), item("b"), item("c"), item("d"))
		val row = JoinedRow("new", "Neu", items, parts = emptyList())

		val reordered = withoutHeroInFront(listOf(row), listOf(item("a"))).single().items

		assertEquals(listOf("b", "c", "a", "d"), reordered.map { it.id })
	}

	@Test
	fun onlyPostersOf3satHaveNoTitle() {
		val poster = item("a", hasPoster = true)

		assertTrue(hasTitleInPoster(poster.copy(channel = "WDR"), testChannelTable))
		assertTrue(hasTitleInPoster(poster.copy(channel = "KiKA"), testChannelTable))
		assertTrue(hasTitleInPoster(poster.copy(channel = "Unknown"), testChannelTable))
		assertTrue(hasTitleInPoster(poster.copy(channel = "ARTE", source = Broadcaster.Arte), testChannelTable))
		assertFalse(hasTitleInPoster(poster.copy(channel = "3sat"), testChannelTable))
		assertFalse(hasTitleInPoster(item("a").copy(channel = "WDR"), testChannelTable))
	}

	@Test
	fun onlySeriesOfArdHaveATitleInTheLandscapePicture() {
		val series = item("a").copy(kind = CatalogItemKind.Series, channel = "WDR")

		assertTrue(hasTitleInCover(series, testChannelTable))
		assertFalse(hasTitleInCover(series.copy(channel = "3sat"), testChannelTable))
		assertFalse(hasTitleInCover(series.copy(kind = CatalogItemKind.Video), testChannelTable))
		assertFalse(hasTitleInCover(series.copy(source = Broadcaster.Zdf), testChannelTable))
	}

	@Test
	fun phonesOnlyShowSharpPictures() {
		val sources = listOf(Broadcaster.Arte, Broadcaster.Ard, Broadcaster.Srf, Broadcaster.Orf)
		val rows = sources.map { source -> stage(listOf(item(source.key, source, hasPoster = true))) } +
			stage(listOf(item("zdf", Broadcaster.Zdf)))
		fun hero(rows: List<CatalogRow>, isPhone: Boolean) =
			heroItems(rows, testHomeFilter, testRowGroups, isPhone = isPhone).map { it.source }

		assertEquals(listOf(Broadcaster.Ard, Broadcaster.Srf, Broadcaster.Orf, Broadcaster.Zdf), hero(rows, isPhone = true))
		assertEquals(sources + Broadcaster.Zdf, hero(rows, isPhone = false))
	}

	@Test
	fun phonesFillUpWithTheSharpestOfTheOthers() {
		val arte = (1..3).map { item("arte$it", Broadcaster.Arte, hasPoster = true) }
		val rows = listOf(stage(arte + item("wide") + item("poster", hasPoster = true)))

		val hero = heroItems(rows, testHomeFilter, testRowGroups, isPhone = true)

		assertEquals(listOf("poster", "wide", "arte1"), hero.map { it.id })
	}

	@Test
	fun visibleItemStaysFirst() {
		val rows = listOf(Broadcaster.Ard, Broadcaster.Zdf, Broadcaster.Arte).map { source -> stage(listOf(item(source.key, source))) }

		val heroItems = heroItems(rows, testHomeFilter, testRowGroups, firstItem = item("arte", Broadcaster.Arte))

		assertEquals(listOf("arte:arte", "ard:ard", "zdf:zdf"), heroItems.map { it.libraryId })
		assertEquals("ard:ard", heroItems(rows, testHomeFilter, testRowGroups, firstItem = item("gone")).first().libraryId)
	}

	private fun stage(items: List<CatalogItem>) = CatalogRow("stage", "Stage", items, isStage = true)

	private fun ids(rows: List<CatalogRow>) = heroItems(rows, testHomeFilter, testRowGroups).map { it.libraryId }

	private fun item(id: String, source: Broadcaster = Broadcaster.Ard, hasPoster: Boolean = false) =
		CatalogItem(
			id = id,
			source = source,
			kind = CatalogItemKind.Video,
			title = "Title $id",
			durationSeconds = 90 * 60,
			portraitImageUrl = if (hasPoster) "https://example.com/poster.jpg" else null
		)
}

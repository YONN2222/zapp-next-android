package com.yonn2222.zapp.data.catalog.ard

import com.yonn2222.zapp.data.catalog.CatalogItemKind
import okhttp3.HttpUrl.Companion.toHttpUrl
import org.joda.time.DateTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ArdMappingTest {

	private val home = fixture("ard-home", ArdPage::class.java)

	@Test
	fun navigationBannerAndRegionRowsAreSkipped() {
		val types = rowWidgets(home).map { it.type }.toSet()

		assertEquals(setOf("stage", "gridlist"), types)
	}

	@Test
	fun emptyRowsOfAPageAreSkipped() {
		val page = fixture("ard-page-not-embedded", ArdPage::class.java)
		val emptied = page.copy(
			widgets = page.widgets!!.map { it.copy(pagination = ArdPagination(100, 0)) }
		)

		assertEquals(2, rowWidgets(page).size)
		assertEquals(0, rowWidgets(emptied).size)
	}

	@Test
	fun teaserTypesDecideTheKindAndSubPagesAreDropped() {
		val items = rowWidgets(home).flatMap { toItems(it.teasers) }

		assertEquals(
			setOf(CatalogItemKind.Series, CatalogItemKind.Video, CatalogItemKind.Live),
			items.map { it.kind }.toSet()
		)
		assertTrue(items.none { it.detailsUrl!!.contains("/editorial/") })
		assertTrue(items.none { it.title.startsWith("Handverlesene Tipps") })
	}

	@Test
	fun itemsKnowTheirAgeAndWhetherTheyAreForChildren() {
		val teaser = home.widgets!![0].teasers!![1]
		val items = rowWidgets(home).flatMap { toItems(it.teasers) }

		assertTrue(items.any { it.minimumAge == 12 } && items.any { it.minimumAge == null })
		assertEquals(false, toItem(teaser)!!.isForKids)
		assertEquals(true, toItem(teaser.copy(isChildContent = true))!!.isForKids)
	}

	@Test
	fun itemUsesTheTargetIdAndFillsImagePlaceholders() {
		val teaser = home.widgets!![0].teasers!![1]

		val item = toItem(teaser)!!

		assertEquals(teaser.links!!.target!!.id, item.id)
		assertEquals(teaser.links.target.href, item.detailsUrl)
		assertTrue(item.landscapeImageUrl!!.endsWith("w=960"))
		assertNull(item.portraitImageUrl)
		assertEquals(2673, item.durationSeconds)
		assertEquals("ARD", item.channel)
		assertEquals("Charité", item.title)
		assertEquals("Die 5. Staffel der Historienserie führt ins Berlin von 1831", item.subtitle)
	}

	@Test
	fun titlesEndBeforeTheVerticalBar() {
		val teaser = home.widgets!![0].teasers!![1]
		val title = "Cold Case Kaspar Hauser | Die Wahrheit hinter dem Mythos"

		val withoutShow = toItem(teaser.copy(mediumTitle = title, show = null))!!
		val withShow = toItem(teaser.copy(mediumTitle = title, show = ArdShow("Doku | Reihe")))!!
		val withDash = toItem(teaser.copy(mediumTitle = "James Bond 007 - Goldfinger", show = null))!!

		assertEquals("Cold Case Kaspar Hauser", withoutShow.title)
		assertEquals("Die Wahrheit hinter dem Mythos", withoutShow.subtitle)
		assertEquals("Doku", withShow.subtitle)
		assertEquals("James Bond 007 - Goldfinger", withDash.title)
		assertNull(withDash.subtitle)
	}

	@Test
	fun incompleteAndForeignTeasersAreDropped() {
		val teaser = home.widgets!![0].teasers!![1]
		val foreign = ArdLinks(target = ArdLink("id", "https://example.com/item/id"))
		val unencrypted = ArdLinks(target = ArdLink("id", "http://api.ardmediathek.de/item/id"))

		assertNull(toItem(ArdTeaser()))
		assertNull(toItem(teaser.copy(mediumTitle = null, shortTitle = null, longTitle = null)))
		assertNull(toItem(teaser.copy(links = foreign)))
		assertNull(toItem(teaser.copy(links = unencrypted)))
	}

	@Test
	fun variantsAreNotShownAsSearchResults() {
		val teasers = fixture("ard-search-vod", ArdWidget::class.java).teasers!!

		val titles = toItems(teasers).map { it.title }

		assertEquals(teasers.size - 1, titles.size)
		assertTrue(titles.none { it.contains("Audiodeskription") })
	}

	@Test
	fun searchCanLeaveOutVideosWithoutSubtitles() {
		fun teaser(features: String) = fixture("ard-search-vod", ArdWidget::class.java).teasers!!.first()
			.copy(binaryFeatures = listOf(features), broadcastedOn = "2026-01-02T20:15:00Z")

		assertEquals(0, toSearchResults(listOf(teaser("AD")), onlyWithSubtitles = true).size)
		val result = toSearchResults(listOf(teaser("UT")), onlyWithSubtitles = true).single()
		assertEquals(DateTime.parse("2026-01-02T20:15:00Z"), result.publishedAt)
	}

	@Test
	fun publisherNamesBecomeChannelsOfTheApp() {
		assertEquals("ARD", toChannel("Das Erste"))
		assertEquals("RBB", toChannel("rbb"))
		assertEquals("ARTE", toChannel("arte"))
		assertEquals("HR", toChannel("hr-fernsehen"))
		assertEquals("ARD-alpha", toChannel("ARD alpha"))
		assertEquals("Neuer Sender", toChannel("Neuer Sender"))
	}

	@Test
	fun seasonsLeaveOutVariantLists() {
		val series = fixture("ard-grouping-seasoned", ArdPage::class.java)
		val original = fixture("ard-grouping-originalversion", ArdPage::class.java)

		assertEquals(listOf("Staffel 5"), seasonWidgets(series).map { it.title })
		assertEquals(5, seasonNumber(seasonWidgets(series).first().links!!.self!!.href!!.toHttpUrl()))
		assertEquals(listOf("Staffel 1"), seasonWidgets(original).map { it.title })
	}

	@Test
	fun seriesWithoutSeasonsUseTheListOfAllEpisodes() {
		val series = fixture("ard-grouping-seasoned", ArdPage::class.java)
		val unseasoned = series.copy(
			widgets = series.widgets!!.filter { it.compilationType == "itemsOfShow" }
		)

		val teasers = seasonWidgets(unseasoned).flatMap { it.teasers!! }

		// the list mixes episodes with sign language, audio description and a trailer
		assertEquals(listOf(8), toEpisodes(teasers).map { it.number })
	}

	@Test
	fun episodeTitlesDoNotRepeatTheirNumber() {
		val template = fixture("ard-grouping-seasoned", ArdPage::class.java)
			.let { seasonWidgets(it).first().teasers!!.first { teaser -> teaser.coreAssetType == "EPISODE" } }
		val titles = listOf(
			"Folge 3: Das große Spiel",
			"Das große Spiel (S01/E03)",
			"Folge 3",
			"Das große Spiel | Reihe (S01/E03)"
		)

		val episodes = titles.map { title ->
			toEpisodes(listOf(template.copy(mediumTitle = title, longTitle = title))).single()
		}

		assertEquals(
			listOf("Das große Spiel", "Das große Spiel", "Folge 3", "Das große Spiel"),
			episodes.map { it.item.title }
		)
		assertEquals(listOf(3, 3, 3, 3), episodes.map { it.number })
	}

	@Test
	fun episodeNumbersComeFromTheTitle() {
		assertEquals(2, episodeNumber("Folge 1 · Staffel 5 | Babylon Berlin (S05/E02)"))
		assertEquals(3, episodeNumber("Folge 3: Das große Spiel"))
		assertNull(episodeNumber("Teil der Geschichte, Folge 3"))
	}

	@Test
	fun pageCountCoversAllEpisodes() {
		assertEquals(3, pageCount(ArdWidget(pagination = ArdPagination(48, 126))))
		assertEquals(1, pageCount(ArdWidget(pagination = ArdPagination(48, 48))))
		assertEquals(1, pageCount(ArdWidget()))
	}
}

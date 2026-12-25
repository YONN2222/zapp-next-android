package com.yonn2222.zapp.data.catalog.arte

import com.yonn2222.zapp.data.catalog.Broadcaster
import com.yonn2222.zapp.data.catalog.CatalogItem
import com.yonn2222.zapp.data.catalog.CatalogItemKind
import com.yonn2222.zapp.data.catalog.CatalogPage
import com.yonn2222.zapp.data.catalog.clientWithAnswers
import com.yonn2222.zapp.data.catalog.testRowGroups
import com.yonn2222.zapp.data.network.HttpStatusException
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

private fun episode(number: Int) =
	"""{"programId":"$number","title":"Series","subtitle":"Episode $number",
		"kind":{"code":"SHOW","isCollection":false},"episodeInfo":{"episode":$number}}"""

class ArteSourceTest {

	private val series = CatalogItem("RC-1", Broadcaster.Arte, CatalogItemKind.Series, "Series")

	@Test
	fun seasonContainsItsFirstPageAndLoadsTheOthers() = runBlocking {
		val firstPage = """{"zones":[{"code":"collection_subcollection_RC-1_RC-2","title":"Season 1",
			"content":{"data":[${episode(1)}],"pagination":{"links":{"next":"https://api.arte.tv/page=2"}}}}]}"""
		val secondPage = """{"data":[${episode(2)}],"pagination":{"links":{"next":null}}}"""
		val client = clientWithAnswers("/collections/RC-1/" to firstPage, "page=2" to secondPage)
		val source = ArteSource(client, testRowGroups)

		val season = source.loadSeries(series).seasons.single()
		val nextPage = source.loadEpisodes(series, season, season.firstPage!!.nextPage)

		assertEquals("Season 1", season.title)
		assertEquals(listOf("Episode 1"), season.firstPage.episodes.map { it.item.title })
		assertEquals(listOf("Episode 2"), nextPage.episodes.map { it.item.title })
	}

	@Test
	fun failingPageRequestThrows() {
		val source = ArteSource(clientWithAnswers(), testRowGroups)

		assertThrows(HttpStatusException::class.java) {
			runBlocking { source.loadPage(CatalogPage.Home) }
		}
	}
}

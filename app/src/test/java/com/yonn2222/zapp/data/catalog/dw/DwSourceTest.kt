package com.yonn2222.zapp.data.catalog.dw

import com.yonn2222.zapp.data.catalog.Broadcaster
import com.yonn2222.zapp.data.catalog.CatalogItem
import com.yonn2222.zapp.data.catalog.CatalogItemKind
import com.yonn2222.zapp.data.catalog.CatalogPage
import com.yonn2222.zapp.data.catalog.catalogFixture
import com.yonn2222.zapp.data.catalog.clientWithAnswers
import java.io.IOException
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class DwSourceTest {

	private val video = CatalogItem("80269062", Broadcaster.Dw, CatalogItemKind.Video, "Video")

	/** Only the first page of the list can be loaded. */
	private val list = DwSource(clientWithAnswers("/list/mediacenter/1?pageIndex=1" to catalogFixture("dw/dw-list")))

	@Test
	fun homeOnlyHasTheVideos() = runBlocking {
		val items = list.loadPage(CatalogPage.Home).single().items

		assertEquals(listOf("80269062", "80270772"), items.map { it.id })
		assertEquals(1564, items.first().durationSeconds)
		assertEquals("https://static.dw.com/image/80258691_302.jpg", items.last().landscapeImageUrl)
	}

	@Test
	fun documentariesAreTheLongVideos() = runBlocking {
		val items = list.loadPage(CatalogPage.Documentaries).single().items

		assertEquals(listOf("80269062"), items.map { it.id })
	}

	@Test
	fun videoHasAllQualities() = runBlocking {
		val dw = DwSource(clientWithAnswers("/detail/video/80269062" to catalogFixture("dw/dw-video")))

		val show = dw.loadVideo(video)

		assertEquals("Global Us", show.topic)
		assertEquals("1564", show.duration)
		assertEquals("https://hlsvod.dw.com/i/gld/master.m3u8", show.hlsUrl)
		assertTrue(show.videoUrl.endsWith("gld_960x540.mp4"))
		assertTrue(show.videoUrlLow!!.endsWith("gld_480x270.mp4"))
		assertTrue(show.videoUrlHd!!.endsWith("gld_1920x1080.mp4"))
	}

	@Test
	fun plainHttpIsNoStream() {
		val answer = """{"name":"A","mainContent":{"sources":[{"format":"mp4","url":"http://dw.test/a.mp4"}]}}"""
		val dw = DwSource(clientWithAnswers("/detail/video/80269062" to answer))

		assertThrows(IOException::class.java) { runBlocking { dw.loadVideo(video) } }
	}

	@Test
	fun searchFindsTitlesAndDescriptions() = runBlocking {
		suspend fun ids(query: String) = list.search(query).results.map { it.item.id }

		assertEquals(listOf("80270772"), ids("schutzräume"))
		assertEquals(listOf("80269062"), ids("Pakistan."))
		assertEquals(emptyList<String>(), ids("Fußball"))
	}
}

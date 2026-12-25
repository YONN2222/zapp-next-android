package com.yonn2222.zapp.data.search

import com.yonn2222.zapp.data.catalog.Broadcaster
import com.yonn2222.zapp.data.catalog.CatalogRepository
import com.yonn2222.zapp.data.catalog.FakeCatalogSource
import com.yonn2222.zapp.data.catalog.HomeRowsFile
import com.yonn2222.zapp.data.catalog.everyChannel
import com.yonn2222.zapp.data.catalog.testRowGroups
import com.yonn2222.zapp.data.catalog.withoutArd
import com.yonn2222.zapp.data.library.MediathekShow
import java.io.File
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test

class ShowImagesTest {

	@Test
	fun websiteNamesTheBroadcasterAndTheId() {
		assertEquals("ard:Y3JpZDovL3N3", libraryId("https://www.ardmediathek.de/video/Y3JpZDovL3N3"))
		assertEquals(
			"zdf:aufgeben-ist-keine-option-100",
			libraryId("https://www.zdf.de/video/serien/bettys-diagnose-106/aufgeben-ist-keine-option-100")
		)
		assertEquals("zdf:charite-100", libraryId("https://www.zdf.de/serien/charite-100.html"))
		assertEquals("arte:116507-000-A", libraryId("https://www.arte.tv/de/videos/116507-000-A/wenn-muetter/"))
	}

	@Test
	fun otherWebsitesHaveNoItem() {
		assertEquals(null, libraryId("https://www.srf.ch/play/tv/reporter/video/a?urn=urn:srf:video:1"))
		assertEquals(null, libraryId("https://www.zdf.de/"))
		assertEquals(null, libraryId(null))
	}

	@Test
	fun aBroadcasterThatIsSwitchedOffIsNotAskedForPictures() = runBlocking {
		var requests = 0
		var channelFilter = withoutArd
		val ard = FakeCatalogSource(Broadcaster.Ard).apply { beforeVideo = { requests++ } }
		val images = ShowImages(
			CatalogRepository(listOf(ard), testRowGroups, HomeRowsFile(File("unused")), { channelFilter })
		)
		val show = show("https://www.ardmediathek.de/video/a")

		images.loadUrl(show)
		assertEquals(0, requests)

		channelFilter = everyChannel
		images.loadUrl(show)
		assertEquals(1, requests)
	}

	private fun libraryId(website: String?): String? = show(website).itemOfBroadcaster()?.libraryId

	private fun show(website: String?): MediathekShow {
		return MediathekShow(apiId = "1", title = "", channel = "", videoUrl = "", websiteUrl = website)
	}
}

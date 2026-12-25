package com.yonn2222.zapp.data.catalog

import android.app.Application
import com.yonn2222.zapp.data.catalog.ard.ArdSource
import com.yonn2222.zapp.data.settings.EntryOrder
import com.yonn2222.zapp.data.settings.arrangedHome
import com.yonn2222.zapp.data.settings.moreHomeEntries
import java.io.File
import java.util.concurrent.CopyOnWriteArrayList
import kotlinx.coroutines.flow.last
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

private const val GATEWAY = "https://api.ardmediathek.de/page-gateway"

/** A start page of ARD with these rows, what every row and the whole page weigh does not matter here. */
private val ROWS = listOf(
	"Neueste Videos", "Unsere Top-Serien", "Film-Empfehlungen", "Weihnachtsfilme und -serien", "Spannende Dokus und Reportagen",
	"Unsere meistgesehenen Videos", "Crime und spannende Serien", "Comedy und Satire", "Dramaserien", "Romantische Filme",
	"True Crime", "Geschichte", "Wissen", "Immer wieder Weihnachten", "Charité 1831"
)

@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class)
class HomeRequestsTest {

	@get:Rule
	val folder = TemporaryFolder()

	private val requests = CopyOnWriteArrayList<String>()

	private val client = fakeHttpClient { request ->
		val url = request.url.toString()
		requests.add(url)
		val widgets = ROWS.mapIndexed { index, title ->
			"""{"id":"w$index","title":"$title","type":"gridlist","links":{"self":{"href":"$GATEWAY/widgets/w$index"}}}"""
		}
		val teaser = """{"mediumTitle":"Film","duration":5400,"type":"ondemand",""" +
			""""links":{"target":{"id":"${request.url.pathSegments.last()}","href":"$GATEWAY/pages/x"}}}"""

		FakeAnswer(200, if ("pages" in request.url.pathSegments) """{"widgets":$widgets}""" else """{"teasers":[$teaser]}""")
	}

	private var order = EntryOrder()

	private fun repository(homeGroups: () -> Set<String>?, directory: File) = CatalogRepository(
		listOf(ArdSource(client, testRowGroups)), testRowGroups, HomeRowsFile(directory), { everyChannel },
		homeGroups = homeGroups
	)

	private fun switchedOn(): Set<String> {
		val rules = testHomeFilter.rules
		val hidden = arrangedHome(order, testRowGroups, rules).hiddenKeys
		return (rules.rows + moreHomeEntries(testRowGroups, rules)).toSet() - hidden
	}

	@Test
	fun rowsThatAreOffAreNotAskedFor() = runBlocking {
		repository({ null }, folder.newFolder()).loadPage(CatalogPage.Home).last()
		val before = requests.size
		requests.clear()

		repository(::switchedOn, folder.newFolder()).loadPage(CatalogPage.Home).last()

		println("MEASURE requests of the start page of ARD: before $before, after ${requests.size}")
		assertEquals(15, before)
		assertEquals(testHomeFilter.rules.rows.size + 1, requests.size)
	}

	@Test
	fun aRowThatIsSwitchedOnIsLoadedAtOnce() = runBlocking {
		val directory = folder.newFolder()
		val repository = repository(::switchedOn, directory)
		repository.loadPage(CatalogPage.Home).last()
		requests.clear()
		repository.loadPage(CatalogPage.Home).last()
		assertEquals(0, requests.size)

		order = EntryOrder(hiddenKeys = arrangedHome(EntryOrder(), testRowGroups, testHomeFilter.rules).hiddenKeys - "crime")
		val rows = repository.loadPage(CatalogPage.Home).last()

		assertEquals(1, rows.count { it.group == "crime" })
	}
}

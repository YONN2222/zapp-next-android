package com.yonn2222.zapp.data.personal

import android.app.Application
import com.yonn2222.zapp.data.catalog.Broadcaster
import com.yonn2222.zapp.data.catalog.CatalogItem
import com.yonn2222.zapp.data.catalog.CatalogItemKind
import com.yonn2222.zapp.data.catalog.CatalogRepository
import com.yonn2222.zapp.data.catalog.FakeCatalogSource
import com.yonn2222.zapp.data.catalog.HomeRowsFile
import com.yonn2222.zapp.data.catalog.JoinedRow
import com.yonn2222.zapp.data.catalog.everyChannel
import com.yonn2222.zapp.data.catalog.testRowGroups
import com.yonn2222.zapp.data.catalog.testSimilarShows
import com.yonn2222.zapp.data.catalog.withoutArd
import java.io.IOException
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class)
class SimilarShowsTest {

	@get:Rule
	val temporaryFolder = TemporaryFolder()

	@Test
	fun recommendationsAreOnlyAskedForOnceADayAlsoAfterARestart() = runBlocking {
		val arte = FakeCatalogSource(Broadcaster.Arte)
		val catalog = CatalogRepository(listOf(arte), testRowGroups, HomeRowsFile(temporaryFolder.root), { everyChannel })
		arte.recommendations = listOf(series("a"), series("b"), series("c"))

		suspend fun findAfterRestart() =
			testSimilarShows(catalog, listOf(arte), temporaryFolder.root).find(series("shown")).map { it.title }

		assertEquals(listOf("a", "b", "c"), findAfterRestart())
		arte.error = IOException()
		assertEquals(listOf("a", "b", "c"), findAfterRestart())
	}

	@Test
	fun aBroadcasterThatIsSwitchedOffIsNotAsked() = runBlocking {
		val ard = FakeCatalogSource(Broadcaster.Ard)
		val catalog = CatalogRepository(listOf(ard), testRowGroups, HomeRowsFile(temporaryFolder.root), { withoutArd })
		ard.recommendations = listOf(series("a"), series("b"), series("c"))
		val saved = CatalogItem("saved", Broadcaster.Ard, CatalogItemKind.Series, "saved")

		assertEquals(emptyList<CatalogItem>(), testSimilarShows(catalog, listOf(ard), temporaryFolder.root).find(saved))
	}

	private fun series(name: String) = CatalogItem(name, Broadcaster.Arte, CatalogItemKind.Series, name)

	private fun row(group: String, vararg names: String) = JoinedRow(group, group, names.map(::series), parts = emptyList())

	private val rows = listOf(row("comedy", "lol"), row("crime", "shown", "b", "c", "tip"))

	private fun choose(minimum: Int, genre: String? = "crime") = chooseSimilarShows(
		listOf(series("tip")), genre, rows, ShowKeys().apply { add(series("shown")) }, minimum
	).map { it.title }

	@Test
	fun recommendationsComeFirstThenTheGenreAndNothingTwice() {
		assertEquals(listOf("tip", "b", "c"), choose(minimum = 3))
	}

	@Test
	fun tooFewShowNothing() {
		assertEquals(emptyList<String>(), choose(minimum = 4))
		assertEquals(listOf("tip"), choose(minimum = 1, genre = null))
	}
}

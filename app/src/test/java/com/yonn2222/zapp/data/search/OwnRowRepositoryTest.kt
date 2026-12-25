package com.yonn2222.zapp.data.search

import android.app.Application
import com.yonn2222.zapp.data.catalog.Broadcaster
import com.yonn2222.zapp.data.catalog.ChannelFilter
import com.yonn2222.zapp.data.catalog.FakeCatalogSource
import com.yonn2222.zapp.data.catalog.SearchResult
import com.yonn2222.zapp.data.catalog.everyChannel
import com.yonn2222.zapp.data.catalog.testChannelTable
import com.yonn2222.zapp.data.profiles.ActiveProfile
import com.yonn2222.zapp.data.settings.AppSettings
import java.io.File
import kotlin.time.Duration.Companion.minutes
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class)
class OwnRowRepositoryTest {

	@get:Rule
	val temporaryFolder = TemporaryFolder()

	private val zdf = FakeCatalogSource(Broadcaster.Zdf)
	private var currentMillis = 0L
	private var channelFilter = everyChannel
	private val search = SearchRequest("krimi", SearchFilter(setOf("zdf"), minMinutes = 45), SearchOrder.Newest)

	/** Reads everything from the device again, like after a restart. */
	private val context = RuntimeEnvironment.getApplication()

	private fun createRepository() = OwnRowRepository(
		setting = AppSettings(context, ActiveProfile(context)).ownRows,
		catalogSearch = CatalogSearch(listOf(zdf), { channelFilter }),
		channelFilter = { channelFilter },
		cacheFile = File(temporaryFolder.root, "rows.json"),
		currentMillis = { currentMillis }
	)

	@Test
	fun rowSurvivesARestartWithItsFilter() {
		createRepository().save(" Krimis ", search)

		val row = createRepository().rows.value.single()

		assertEquals("Krimis", row.title)
		assertEquals(search, row.search)
	}

	@Test
	fun rowsCanBeRenamedAndDeleted() {
		val repository = createRepository()
		repository.save("a", search)
		repository.save("b", search)
		val (first, second) = repository.rows.value

		repository.rename(first.key, "c")
		repository.delete(second.key)

		assertEquals(listOf(first.copy(title = "c")), createRepository().rows.value)
	}

	@Test
	fun thereAreAtMostTenRows() {
		val repository = createRepository()

		repeat(10) { assertTrue(repository.save("$it", search)) }

		assertFalse(repository.save("too many", search))
		assertEquals(10, repository.rows.value.size)
	}

	@Test
	fun rowTakesTheFirst24ItemsOfSeveralPages() = runTest {
		zdf.searchPages = (0..4).map { page -> List(10) { SearchResult(zdf.item("$page-$it")) } }
		val repository = createRepository()
		repository.save("a", search)

		val items = repository.loadItems(repository.rows.value.single()).toList().single()

		assertEquals(24, items.size)
		assertEquals("2-3", items.last().id)
	}

	@Test
	fun savedItemsOfASwitchedOffChannelAreGone() = runTest {
		zdf.searchPages = listOf(listOf(SearchResult(zdf.item("a")), SearchResult(zdf.item("neo").copy(channel = "ZDFneo"))))
		val repository = createRepository()
		repository.save("a", search)
		val row = repository.rows.value.single()
		repository.loadItems(row).toList()

		channelFilter = ChannelFilter(testChannelTable, channelsOff = setOf("zdf_neo"))

		assertEquals(listOf(listOf("a")), repository.loadItems(row).toList().map { items -> items.map { it.id } })
	}

	@Test
	fun knownItemsAppearFirstAndAreLoadedAgainLater() = runTest {
		zdf.searchPages = listOf(listOf(SearchResult(zdf.item("old"))))
		createRepository().apply {
			save("a", search)
			loadItems(rows.value.single()).toList()
		}
		zdf.searchPages = listOf(listOf(SearchResult(zdf.item("new"))))

		suspend fun loadAfterRestart(isRefresh: Boolean = false): List<List<String>> {
			val repository = createRepository()
			return repository.loadItems(repository.rows.value.single(), isRefresh).toList().map { items -> items.map { it.id } }
		}

		currentMillis += 29.minutes.inWholeMilliseconds
		assertEquals(listOf(listOf("old")), loadAfterRestart())
		assertEquals(listOf(listOf("old"), listOf("new")), loadAfterRestart(isRefresh = true))

		zdf.searchPages = listOf(listOf(SearchResult(zdf.item("newest"))))
		currentMillis += 30.minutes.inWholeMilliseconds
		assertEquals(listOf(listOf("new"), listOf("newest")), loadAfterRestart())

		zdf.searchPages = listOf(emptyList())
		currentMillis += 30.minutes.inWholeMilliseconds
		assertEquals(listOf(listOf("newest")), loadAfterRestart())
	}
}

package com.yonn2222.zapp.ui.grid

import android.app.Application
import com.yonn2222.zapp.data.catalog.Broadcaster
import com.yonn2222.zapp.data.catalog.CatalogPage
import com.yonn2222.zapp.data.catalog.CatalogRepository
import com.yonn2222.zapp.data.catalog.CatalogRow
import com.yonn2222.zapp.data.catalog.FakeCatalogSource
import com.yonn2222.zapp.data.catalog.HomeRowsFile
import com.yonn2222.zapp.data.catalog.everyChannel
import com.yonn2222.zapp.data.catalog.testHomeFilter
import com.yonn2222.zapp.data.catalog.testRowGroups
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class)
class GridViewModelTest {

	@get:Rule
	val temporaryFolder = TemporaryFolder()

	private val ard = FakeCatalogSource(Broadcaster.Ard)
	private val zdf = FakeCatalogSource(Broadcaster.Zdf)

	@Before
	fun setUp() {
		Dispatchers.setMain(UnconfinedTestDispatcher())
	}

	@After
	fun tearDown() {
		Dispatchers.resetMain()
	}

	@Test
	fun everyBroadcasterDeliversItsNextItems() = runBlocking {
		ard.addRow("Krimis", listOf("a", "b"), listOf("b", "c"), listOf("d"))
		zdf.addRow("Packende Krimis", listOf("e", "f"), listOf("g"))
		val viewModel = createViewModel()
		assertEquals(listOf("ard:a", "zdf:e", "ard:b", "zdf:f"), ids(viewModel))

		viewModel.loadMore()
		assertEquals(listOf("ard:a", "zdf:e", "ard:b", "zdf:f", "zdf:g", "ard:c"), ids(viewModel))

		viewModel.loadMore()
		assertEquals("ard:d", ids(viewModel).last())
		assertEquals(false, viewModel.state.value.row?.hasMoreItems)
	}

	@Test
	fun failedBroadcasterIsAskedAgainWithTheNextPage() = runBlocking {
		ard.addRow("Krimis", listOf("a", "b"), listOf("c"))
		zdf.addRow("Packende Krimis", listOf("e", "f"), listOf("g"))
		val viewModel = createViewModel()
		ids(viewModel)

		ard.error = IOException()
		viewModel.loadMore()
		assertEquals("zdf:g", ids(viewModel).last())

		viewModel.loadMore()
		assertEquals(true, viewModel.state.first { !it.isLoading }.hasFailed)
		assertEquals(5, ids(viewModel).size)

		ard.error = null
		viewModel.loadMore()
		assertEquals("ard:c", ids(viewModel).last())
	}

	private fun createViewModel() = GridViewModel(
		listOf(CatalogPage.Films),
		rowKey = "crime",
		CatalogRepository(listOf(ard, zdf), testRowGroups, HomeRowsFile(temporaryFolder.root), { everyChannel }),
		testRowGroups,
		testHomeFilter
	)

	private suspend fun ids(viewModel: GridViewModel): List<String> {
		return viewModel.state.first { !it.isLoading }.row!!.items.map { it.libraryId }
	}

	private fun FakeCatalogSource.addRow(title: String, vararg pages: List<String>) {
		rows = listOf(CatalogRow(title, title, pages.first().map(::item), nextPage = "1".takeIf { pages.size > 1 }))
		rowPages = pages.map { ids -> ids.map(::item) }
	}
}

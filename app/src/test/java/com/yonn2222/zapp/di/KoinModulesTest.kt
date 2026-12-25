package com.yonn2222.zapp.di

import android.app.Application
import androidx.test.core.app.ApplicationProvider
import androidx.work.testing.WorkManagerTestInitHelper
import com.yonn2222.zapp.data.catalog.Broadcaster
import com.yonn2222.zapp.data.catalog.CatalogItem
import com.yonn2222.zapp.data.catalog.CatalogItemKind
import com.yonn2222.zapp.data.catalog.CatalogPage
import com.yonn2222.zapp.player.Player
import com.yonn2222.zapp.ui.classic.ClassicViewModel
import com.yonn2222.zapp.ui.collections.CollectionViewModel
import com.yonn2222.zapp.ui.details.DetailsViewModel
import com.yonn2222.zapp.ui.download.DownloadViewModel
import com.yonn2222.zapp.ui.grid.GridViewModel
import com.yonn2222.zapp.ui.history.HistoryViewModel
import com.yonn2222.zapp.ui.home.HomeViewModel
import com.yonn2222.zapp.ui.home.PageViewModel
import com.yonn2222.zapp.ui.library.LibraryViewModel
import com.yonn2222.zapp.ui.live.LiveViewModel
import com.yonn2222.zapp.ui.main.PlaybackViewModel
import com.yonn2222.zapp.ui.program.ProgramViewModel
import com.yonn2222.zapp.ui.search.SearchViewModel
import com.yonn2222.zapp.ui.sync.SyncViewModel
import java.io.IOException
import okhttp3.OkHttpClient
import org.junit.After
import org.junit.Test
import org.junit.runner.RunWith
import org.koin.android.ext.koin.androidContext
import org.koin.core.context.startKoin
import org.koin.core.context.stopKoin
import org.koin.core.parameter.parametersOf
import org.koin.dsl.module
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class)
class KoinModulesTest {

	private val context = ApplicationProvider.getApplicationContext<Application>()

	@After
	fun tearDown() = stopKoin()

	/** Everything the app creates is needed by one of them. */
	@Test
	fun everyPageAndThePlayerCanBeCreated() {
		WorkManagerTestInitHelper.initializeTestWorkManager(context)
		val koin = startKoin {
			androidContext(context)
			modules(KoinModules.AppModule, module { single { offlineClient() } })
		}.koin
		val film = CatalogItem("film", Broadcaster.Ard, CatalogItemKind.Video, "Film")

		koin.get<PlaybackViewModel>()
		koin.get<HomeViewModel>()
		koin.get<PageViewModel> { parametersOf(CatalogPage.Home) }
		koin.get<GridViewModel> { parametersOf(listOf(CatalogPage.Home), "crime") }
		koin.get<DetailsViewModel> { parametersOf(film) }
		koin.get<DownloadViewModel>()
		koin.get<SearchViewModel>()
		koin.get<ClassicViewModel>()
		koin.get<LibraryViewModel>()
		koin.get<CollectionViewModel>()
		koin.get<HistoryViewModel>()
		koin.get<LiveViewModel>()
		koin.get<SyncViewModel>()
		koin.get<ProgramViewModel>()
		koin.get<Player>().destroy()
	}

	private fun offlineClient() = OkHttpClient.Builder()
		.addInterceptor { throw IOException("offline") }
		.build()
}

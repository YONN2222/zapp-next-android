package com.yonn2222.zapp.di

import android.app.Application
import androidx.test.core.app.ApplicationProvider
import com.yonn2222.zapp.data.catalog.CatalogPage
import com.yonn2222.zapp.data.catalog.FakeAnswer
import com.yonn2222.zapp.data.catalog.ard.fixtureText
import com.yonn2222.zapp.data.catalog.catalogFixture
import com.yonn2222.zapp.data.catalog.fakeHttpClient
import com.yonn2222.zapp.data.catalog.zdf.homeHtml
import com.yonn2222.zapp.data.search.OwnRowRepository
import com.yonn2222.zapp.data.search.SearchFilter
import com.yonn2222.zapp.data.search.SearchOrder
import com.yonn2222.zapp.data.search.SearchRequest
import com.yonn2222.zapp.data.network.UserAgentInterceptor
import com.yonn2222.zapp.ui.home.HomeViewModel
import com.yonn2222.zapp.ui.home.PageViewModel
import java.util.concurrent.CopyOnWriteArrayList
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withTimeout
import okhttp3.HttpUrl
import okhttp3.OkHttpClient
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.koin.android.ext.koin.androidContext
import org.koin.core.context.startKoin
import org.koin.core.context.stopKoin
import org.koin.core.parameter.parametersOf
import org.koin.dsl.module
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** The servers refuse an address that asks too often, so starting the app again must not ask anybody. */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class)
class SecondStartTest {

	private val requests = CopyOnWriteArrayList<HttpUrl>()

	@Before
	fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

	@After
	fun tearDown() {
		stopKoin()
		Dispatchers.resetMain()
	}

	@Test
	fun homeAsksNobodyAtTheSecondStart() = runBlocking {
		val firstRows = openHome()
		assertEquals(
			setOf(
				"api.ardmediathek.de", "www.zdf.de", "api.zdf.de", "api.arte.tv", "il.srgssr.ch", "on.orf.at",
				"www.phoenix.de", "api.dw.com"
			),
			requests.map { it.host }.toSet()
		)

		requests.clear()
		val secondRows = openHome()

		assertEquals(emptyList<HttpUrl>(), requests)

		assertEquals(firstRows, secondRows)
	}

	/** Starts the app with nothing but what is stored on the device. @return keys of all rows of the start page */
	private suspend fun openHome(): List<String> = withTimeout(60_000) {
		stopKoin()
		val koin = startKoin {
			androidContext(ApplicationProvider.getApplicationContext())
			modules(KoinModules.AppModule, module { single { fakeBroadcasters() } })
		}.koin
		val ownRows = koin.get<OwnRowRepository>()
		if (ownRows.rows.value.isEmpty()) {
			ownRows.save("Krimis", SearchRequest("krimi", SearchFilter(setOf("ard")), SearchOrder.Relevance))
		}

		val page = koin.get<PageViewModel> { parametersOf(CatalogPage.Home) }
		page.load()
		val state = page.state.first { !it.isLoading && it.rows.isNotEmpty() }

		val home = koin.get<HomeViewModel>()
		home.loadOwnRows()
		val own = home.ownRows.first { rows -> rows.values.any { it.isNotEmpty() } }

		state.rows.map { it.key } + own.keys.map { it.key }
	}

	/** Umami drops everything that looks like a program without a name of its own, and still says that it worked. */
	@Test
	fun theAppAlwaysTellsItsOwnName() {
		val client = startKoin {
			androidContext(ApplicationProvider.getApplicationContext())
			modules(KoinModules.AppModule)
		}.koin.get<OkHttpClient>()

		assertTrue(client.interceptors.any { it is UserAgentInterceptor })
	}

	private fun fakeBroadcasters(): OkHttpClient = fakeHttpClient { request ->
		val url = request.url
		requests.add(url)

		val answer = when (url.host) {
			"api.ardmediathek.de" -> fixtureText(
				when {
					"search" in url.pathSegments -> "ard-search-vod"
					"pages" in url.pathSegments -> "ard-page-not-embedded"
					else -> "ard-widget-page"
				}
			)
			"www.zdf.de" -> homeHtml()
			"api.zdf.de" -> catalogFixture("zdf/home")
			"api.arte.tv" -> catalogFixture(if ("player" in url.pathSegments) "arte/arte-player-live" else "arte/arte-page-home")
			"il.srgssr.ch" -> catalogFixture("srf/srf-media-list")
			"on.orf.at" -> catalogFixture("orf/orf-home", "html")
			"www.phoenix.de" -> catalogFixture("phoenix/phoenix-documentaries")
			"api.dw.com" -> catalogFixture("dw/dw-list")
			else -> null
		}
		if (answer == null) FakeAnswer(404) else FakeAnswer(200, answer)
	}
}

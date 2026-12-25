package com.yonn2222.zapp.ui.main

import android.app.Application
import androidx.compose.ui.test.hasText
import com.yonn2222.zapp.data.settings.AppSettings
import com.yonn2222.zapp.data.settings.EntryOrder
import com.yonn2222.zapp.ui.television.TelevisionApp
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, qualifiers = "de-w411dp-h891dp-xhdpi")
class ClassicModeTest {

	@get:Rule
	val app = TelevisionApp()

	private val settings: AppSettings
		get() = app.koin.get()

	private fun shows(text: String) = app.compose.onAllNodes(hasText(text)).fetchSemanticsNodes().isNotEmpty()

	@Test
	fun theAppOpensOnLiveAndAsksNothingOfTheCatalog() {
		settings.classicMode.set(true)

		app.start()

		app.waitFor { shows("Suche") && shows("Meine Liste") }
		assertEquals(false, shows("Start"))
		assertEquals(0, app.ard.pageRequests + app.zdf.pageRequests)
	}

	@Test
	fun theAppOpensOnTheFirstPlaceIfLiveIsHidden() {
		settings.classicMode.set(true)
		settings.bottomBar.set(EntryOrder(keys = listOf("search", "my_list"), hiddenKeys = setOf("live")))

		app.start()

		app.waitFor { shows("Mediathek durchsuchen") }
		assertEquals(false, shows("Live"))
	}

	@Test
	fun switchingItOnLeadsToItsSwitch() {
		app.start()
		app.waitFor { shows("Start") }

		app.compose.runOnUiThread { settings.classicMode.set(true) }

		app.waitFor { shows("Klassischer Modus") && !shows("Start mit") }
		assertEquals(false, shows("Start"))
	}
}

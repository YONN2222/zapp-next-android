package com.yonn2222.zapp.ui.main

import android.app.Application
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.performClick
import com.yonn2222.zapp.data.library.SavedItemRepository
import com.yonn2222.zapp.ui.television.TelevisionApp
import com.yonn2222.zapp.ui.television.series
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, qualifiers = "de-w411dp-h891dp-xhdpi")
class HomeArrowsTest {

	@get:Rule
	val app = TelevisionApp()

	private fun shows(text: String) = app.compose.onAllNodes(hasText(text)).fetchSemanticsNodes().isNotEmpty()

	@Test
	fun theHeadingOfMyListLeadsToAllOfIt() {
		val library: SavedItemRepository = app.koin.get()
		runBlocking { app.ard.series("Saved", 2).forEach { library.toggle(it) } }
		app.showRows("my_list")
		app.start()
		val heading = hasText("Meine Liste") and hasClickLabel("Alle anzeigen")
		app.waitFor { app.compose.onAllNodes(heading).fetchSemanticsNodes().isNotEmpty() }

		app.compose.onNode(heading).performClick()

		app.waitFor { shows("Gemerkt") }
	}

	private fun hasClickLabel(label: String) = androidx.compose.ui.test.SemanticsMatcher("click label $label") { node ->
		node.config.getOrElseNullable(androidx.compose.ui.semantics.SemanticsActions.OnClick) { null }?.label == label
	}
}

package com.yonn2222.zapp.ui.television

import android.app.Application
import android.view.KeyEvent.KEYCODE_BACK
import android.view.KeyEvent.KEYCODE_DPAD_CENTER
import android.view.KeyEvent.KEYCODE_DPAD_DOWN
import android.view.KeyEvent.KEYCODE_DPAD_LEFT
import android.view.KeyEvent.KEYCODE_DPAD_RIGHT
import android.view.KeyEvent.KEYCODE_DPAD_UP
import androidx.compose.ui.semantics.ScrollAxisRange
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasContentDescription
import com.yonn2222.zapp.BuildConfig
import com.yonn2222.zapp.R
import com.yonn2222.zapp.data.catalog.CatalogRow
import com.yonn2222.zapp.data.catalog.SearchResult
import java.io.IOException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** The pages of the rail, each with the keys of a remote control. */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, qualifiers = TELEVISION)
class TelevisionPagesTest {

	@get:Rule
	val app = TelevisionApp()

	@Before
	fun setUp() {
		app.showRows("crime")
		app.ard.rows = listOf(
			CatalogRow("stage", "Stage", app.ard.series("Stage", 1), isStage = true),
			CatalogRow("crime", "Krimis", app.ard.series("Crime", 5))
		)
	}

	@Test
	fun liveBeginsWithTheFirstChannelAndItsButtonsAreAbove() {
		open("Live")

		app.assertFocus("Show of das_erste")
		app.press(KEYCODE_DPAD_DOWN, KEYCODE_DPAD_RIGHT)
		app.assertFocus("Show of phoenix")
		app.press(KEYCODE_DPAD_UP, KEYCODE_DPAD_LEFT, KEYCODE_DPAD_UP)
		app.assertFocus("Alle")
		app.press(KEYCODE_DPAD_RIGHT, KEYCODE_DPAD_RIGHT, KEYCODE_DPAD_RIGHT, KEYCODE_DPAD_RIGHT)
		app.assertFocus("Programm")
		app.press(KEYCODE_DPAD_RIGHT)
		app.assertFocus("Sender anordnen")

		app.press(KEYCODE_DPAD_DOWN, KEYCODE_BACK)
		app.assertFocus("Live")
	}

	@Test
	fun lettersAreEnteredAndTheFocusGoesToTheResultsAndBack() {
		app.ard.searchPages = listOf(app.ard.series("Result", 5).map { SearchResult(it, null) })
		open("Suche")

		app.assertFocus("a")
		app.press(KEYCODE_DPAD_CENTER, KEYCODE_DPAD_RIGHT, KEYCODE_DPAD_CENTER, KEYCODE_DPAD_CENTER)
		repeat(7) { app.press(KEYCODE_DPAD_DOWN) }
		app.assertFocus("Leertaste")
		app.press(KEYCODE_DPAD_CENTER, KEYCODE_DPAD_RIGHT, KEYCODE_DPAD_CENTER, KEYCODE_DPAD_CENTER)
		app.waitFor { app.ard.lastQuery == "ab" }
		app.waitFor {
			app.compose.onAllNodes(hasContentDescription("Result 1")).fetchSemanticsNodes().isNotEmpty()
		}

		app.press(KEYCODE_DPAD_RIGHT, KEYCODE_DPAD_RIGHT)
		app.waitFor { app.focusedNames().any { it.startsWith("Result") } }
		// a short line does not lead into the longer one above it
		app.press(KEYCODE_DPAD_DOWN, KEYCODE_DPAD_DOWN, KEYCODE_DPAD_RIGHT, KEYCODE_DPAD_RIGHT)
		app.assertFocus("Result 5")
		app.press(KEYCODE_DPAD_LEFT, KEYCODE_DPAD_LEFT)
		assertTrue(app.focusedNames().toString(), app.focusedNames().none { it.startsWith("Result") })
		app.press(KEYCODE_BACK)
		app.assertFocus("Suche")
	}

	@Test
	fun settingsReturnToTheirRow() {
		open("Einstellungen")
		app.assertFocus("Profile")
		app.press(*IntArray(6) { KEYCODE_DPAD_DOWN })
		app.assertFocus("Mehr")

		app.press(KEYCODE_DPAD_CENTER)
		app.assertFocus("Start")
		app.press(KEYCODE_BACK)
		app.assertFocus("Mehr")
		app.press(KEYCODE_DPAD_LEFT)
		app.assertFocus("Einstellungen")
	}

	@Test
	fun railLeadsToLiveAfterSwitchingToTheClassicMode() {
		open("Einstellungen")
		app.assertFocus("Profile")
		app.press(*IntArray(5) { KEYCODE_DPAD_DOWN })
		app.press(KEYCODE_DPAD_CENTER)
		app.waitFor { !app.isShown("Start") }
		app.assertFocus("Klassischer Modus")

		app.press(KEYCODE_DPAD_LEFT, KEYCODE_DPAD_UP, KEYCODE_DPAD_CENTER)
		app.assertFocus("Neue Sammlung")
		app.press(KEYCODE_DPAD_LEFT, KEYCODE_DPAD_UP, KEYCODE_DPAD_CENTER)
		app.assertFocus("Show of das_erste")
	}

	@Test
	fun detailsSayThatADownloadIsNotOffered() {
		val text = app.context.getString(R.string.download_not_offered)
		app.ard.addSeason("Staffel 1", listOf("one"))
		app.ard.videoUrl = "https://example.com/only-to-watch.csmil"
		app.start()
		app.assertFocus("Abspielen")
		app.press(KEYCODE_DPAD_RIGHT, KEYCODE_DPAD_CENTER)

		app.assertFocus("Folge 1 abspielen")
		if (BuildConfig.DOWNLOADS_ENABLED) app.waitFor { app.isShown(text) } else assertFalse(app.isShown(text))
	}

	@Test
	fun detailsLeadFromTheButtonsToTheEpisodes() {
		app.ard.addSeason("Staffel 1", List(4) { "one ${it + 1}" })
		app.ard.addSeason("Staffel 2", List(2) { "two ${it + 1}" })
		app.start()
		app.assertFocus("Abspielen")
		app.press(KEYCODE_DPAD_RIGHT, KEYCODE_DPAD_CENTER)

		app.assertFocus("Folge 1 abspielen")
		app.press(KEYCODE_DPAD_RIGHT, KEYCODE_DPAD_RIGHT, KEYCODE_DPAD_RIGHT, KEYCODE_DPAD_RIGHT)
		app.assertFocus("Mehr Infos")
		app.press(KEYCODE_DPAD_DOWN)
		app.assertFocus("Staffel 1")
		app.press(KEYCODE_DPAD_RIGHT, KEYCODE_DPAD_CENTER)
		app.assertFocus("Staffel 2")
		app.press(KEYCODE_DPAD_DOWN)
		app.assertFocus("1. Title two 1")
		app.press(KEYCODE_DPAD_UP, KEYCODE_DPAD_UP)
		app.assertFocus("Mehr Infos")
		app.press(KEYCODE_BACK)
		app.assertFocus("Mehr Infos")
		app.press(KEYCODE_DPAD_LEFT)
		app.assertFocus("Abspielen")
	}

	@Test
	fun detailsWithoutEpisodesBeginWithTheFirstButtonThatWorks() {
		app.start()
		app.assertFocus("Abspielen")
		app.press(KEYCODE_DPAD_RIGHT, KEYCODE_DPAD_CENTER)

		app.assertFocus("Merken")
	}

	@Test
	fun longTextsAreReadWithTheArrows() {
		val longText = (1..200).joinToString("\n") { "Line $it of the description." }
		app.ard.rows = listOf(
			CatalogRow("stage", "Stage", app.ard.series("Stage", 1).map { it.copy(description = longText) }, isStage = true)
		)
		app.start()
		app.assertFocus("Abspielen")
		app.press(KEYCODE_DPAD_RIGHT, KEYCODE_DPAD_CENTER)
		app.assertFocus("Merken")
		while ("Mehr Infos" !in app.focusedNames()) app.press(KEYCODE_DPAD_RIGHT)
		app.press(KEYCODE_DPAD_CENTER)
		app.waitFor { textPosition().maxValue() > 0 }
		assertEquals(0f, textPosition().value())

		while (longText !in app.focusedNames()) app.press(KEYCODE_DPAD_DOWN)
		var last = textPosition().value()
		// 6 dp are below the text
		while (textPosition().value() < textPosition().maxValue() - 12) {
			app.press(KEYCODE_DPAD_DOWN)
			val moved = textPosition().value() - last
			// nothing may be skipped
			assertTrue("moved by $moved", moved > 0 && moved < 900)
			last = textPosition().value()
		}

		repeat(40) { app.press(KEYCODE_DPAD_UP) }
		app.assertFocus("Schließen")
	}

	private fun textPosition(): ScrollAxisRange =
		app.compose.onNode(SemanticsMatcher.keyIsDefined(SemanticsProperties.VerticalScrollAxisRange) and hasAnyAncestor(hasPaneTitle()))
			.fetchSemanticsNode().config[SemanticsProperties.VerticalScrollAxisRange]

	private fun hasPaneTitle() = SemanticsMatcher.keyIsDefined(SemanticsProperties.PaneTitle)

	@Test
	fun aPageWithoutConnectionOffersToTryAgain() {
		app.ard.error = IOException()
		app.zdf.error = IOException()
		app.showRows("crime")
		app.start()

		app.assertFocus("Erneut versuchen")
		app.press(KEYCODE_DPAD_LEFT)
		app.assertFocus("Start")
	}

	@Test
	fun emptyListHasSomethingToChoose() {
		open("Meine Liste")

		app.assertFocus("Neue Sammlung")
		app.press(KEYCODE_DPAD_DOWN)
		app.assertFocus("Verlauf")
	}

	@Test
	fun childrenHaveNoSettings() {
		val pages = railPages(isKids = true, isClassic = false)

		assertEquals(listOf(RailPage.Search, RailPage.Home, RailPage.Live, RailPage.MyList), pages)
	}

	private fun open(page: String) {
		app.start()
		app.assertFocus("Abspielen")
		app.press(KEYCODE_BACK, KEYCODE_DPAD_UP, KEYCODE_DPAD_UP)
		while (page !in app.focusedNames()) app.press(KEYCODE_DPAD_DOWN)
		app.press(KEYCODE_DPAD_CENTER)
	}
}

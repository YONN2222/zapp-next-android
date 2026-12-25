package com.yonn2222.zapp.ui.television

import android.app.Application
import android.view.KeyEvent.KEYCODE_BACK
import android.view.KeyEvent.KEYCODE_DPAD_CENTER
import android.view.KeyEvent.KEYCODE_DPAD_DOWN
import android.view.KeyEvent.KEYCODE_DPAD_LEFT
import android.view.KeyEvent.KEYCODE_DPAD_RIGHT
import android.view.KeyEvent.KEYCODE_DPAD_UP
import com.yonn2222.zapp.data.catalog.CatalogItemKind
import com.yonn2222.zapp.data.catalog.CatalogRepository
import com.yonn2222.zapp.data.catalog.CatalogRow
import com.yonn2222.zapp.data.library.SavedItemRepository
import com.yonn2222.zapp.data.settings.LIVE_NOW
import com.yonn2222.zapp.data.settings.MY_LIST
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, qualifiers = TELEVISION)
class TelevisionFocusTest {

	@get:Rule
	val app = TelevisionApp()

	@Before
	fun setUp() {
		app.showRows("crime", "comedy", "history")
		val stage = app.ard.series("Stage", 1)

		app.ard.rows = listOf(
			CatalogRow("stage", "Stage", stage, isStage = true),
			CatalogRow("crime", "Krimis", shorts("Crime", 12), group = "crime"),
			CatalogRow("comedy", "Comedy", shorts("Comedy", 5), group = "comedy"),
			CatalogRow("history", "Geschichte", shorts("Nature", 12), group = "history")
		)
	}

	/** Too short for the large picture, which would take them from the start of their row. */
	private fun shorts(name: String, count: Int) = app.ard.series(name, count).map {
		it.copy(kind = CatalogItemKind.Video, durationSeconds = 40 * 60)
	}

	@Test
	fun startBeginsOnThePlayButtonAndBothButtonsAreReachable() {
		app.start()

		app.assertFocus("Abspielen")
		app.press(KEYCODE_DPAD_RIGHT)
		app.assertFocus("Mehr Infos")
		app.press(KEYCODE_DPAD_RIGHT)
		app.assertFocus("Mehr Infos")
	}

	@Test
	fun everyRowRemembersItsCard() {
		app.start()
		app.assertFocus("Abspielen")
		app.press(KEYCODE_DPAD_DOWN)

		app.press(KEYCODE_DPAD_RIGHT, KEYCODE_DPAD_RIGHT, KEYCODE_DPAD_RIGHT, KEYCODE_DPAD_RIGHT, KEYCODE_DPAD_RIGHT, KEYCODE_DPAD_RIGHT)
		app.assertFocus("Crime 7")
		app.press(KEYCODE_DPAD_DOWN)
		app.assertFocus("Comedy 1")
		app.press(KEYCODE_DPAD_RIGHT, KEYCODE_DPAD_RIGHT, KEYCODE_DPAD_RIGHT, KEYCODE_DPAD_RIGHT)
		app.assertFocus("Comedy 5")
		// the other rows have cards further to the right
		app.press(KEYCODE_DPAD_RIGHT)
		app.assertFocus("Comedy 5")
		app.press(KEYCODE_DPAD_UP)
		app.assertFocus("Crime 7")
		app.press(KEYCODE_DPAD_DOWN)
		app.assertFocus("Comedy 5")
	}

	@Test
	fun leftFromTheFirstCardOpensTheRailAndRightAndBackReturnToTheCard() {
		app.start()
		app.assertFocus("Abspielen")
		app.press(KEYCODE_DPAD_DOWN)
		app.press(KEYCODE_DPAD_RIGHT, KEYCODE_DPAD_LEFT)
		app.assertFocus("Crime 1")

		app.press(KEYCODE_DPAD_LEFT)
		app.assertFocus("Start")
		app.press(KEYCODE_DPAD_UP, KEYCODE_DPAD_RIGHT)
		app.assertFocus("Crime 1")
		app.press(KEYCODE_DPAD_LEFT, KEYCODE_BACK)
		app.assertFocus("Crime 1")
		assertFalse(app.compose.activity.isFinishing)
	}

	@Test
	fun backOpensTheRailAndASecondTimeLeavesTheApp() {
		app.start()
		app.assertFocus("Abspielen")
		app.press(KEYCODE_DPAD_DOWN)
		app.press(KEYCODE_DPAD_DOWN, KEYCODE_DPAD_RIGHT)
		app.assertFocus("Comedy 2")

		app.press(KEYCODE_BACK)
		app.assertFocus("Start")
		app.press(KEYCODE_DPAD_RIGHT)
		app.assertFocus("Comedy 2")
		app.press(KEYCODE_BACK, KEYCODE_BACK)
		assertTrue(app.compose.activity.isFinishing)
	}

	@Test
	fun backFromTheDetailsReturnsToTheCard() {
		app.start()
		app.assertFocus("Abspielen")
		app.press(KEYCODE_DPAD_DOWN)
		app.press(KEYCODE_DPAD_DOWN, KEYCODE_DPAD_DOWN, KEYCODE_DPAD_RIGHT, KEYCODE_DPAD_RIGHT)
		app.assertFocus("Nature 3")

		app.press(KEYCODE_DPAD_CENTER)
		app.waitFor { app.focusedNames().none { "Nature 3" in it } }
		app.press(KEYCODE_BACK)
		app.assertFocus("Nature 3")
		app.press(KEYCODE_DPAD_UP)
		app.assertFocus("Comedy 1")
	}

	@Test
	fun everyPageOfTheRailOpensAndKeepsItsCard() {
		app.start()
		app.assertFocus("Abspielen")
		app.press(KEYCODE_DPAD_DOWN)
		app.press(KEYCODE_DPAD_RIGHT, KEYCODE_BACK)
		app.assertFocus("Start")
		app.press(KEYCODE_DPAD_DOWN, KEYCODE_DPAD_DOWN)
		app.assertFocus("Serien")
		app.press(KEYCODE_DPAD_CENTER)
		app.assertFocus("Abspielen")
		app.press(KEYCODE_DPAD_DOWN, KEYCODE_DPAD_DOWN)
		app.assertFocus("Comedy 1")
		app.press(KEYCODE_BACK)
		app.assertFocus("Serien")

		app.press(KEYCODE_DPAD_UP, KEYCODE_DPAD_UP, KEYCODE_DPAD_CENTER)
		app.assertFocus("Crime 2")
		app.press(KEYCODE_BACK, KEYCODE_DPAD_DOWN, KEYCODE_DPAD_DOWN, KEYCODE_DPAD_CENTER)
		app.assertFocus("Comedy 1")
	}

	@Test
	fun railHasEveryPage() {
		app.start()
		app.assertFocus("Abspielen")
		app.press(KEYCODE_DPAD_LEFT, KEYCODE_DPAD_UP, KEYCODE_DPAD_UP)
		app.assertFocus("Mein Profil")
		app.press(KEYCODE_DPAD_UP)
		app.assertFocus("Mein Profil")

		listOf("Suche", "Start", "Live", "Serien", "Filme", "Dokus", "Meine Liste", "Einstellungen", "Einstellungen").forEach {
			app.press(KEYCODE_DPAD_DOWN)
			app.assertFocus(it)
		}
	}

	@Test
	fun focusStaysInTheRowWhenItsCardIsGone() {
		val saved = app.ard.series("Saved", 3)
		val library: SavedItemRepository = app.koin.get()
		app.showRows("crime", MY_LIST, "comedy")
		runBlocking { saved.reversed().forEach { library.toggle(it) } }
		app.start()
		app.assertFocus("Abspielen")
		app.press(KEYCODE_DPAD_DOWN, KEYCODE_DPAD_DOWN, KEYCODE_DPAD_RIGHT)
		app.assertFocus("Saved 2")

		runBlocking { library.toggle(saved[1]) }
		app.waitFor { app.focusedNames().none { "Saved 2" in it } }
		app.waitFor { app.focusedNames().any { it.startsWith("Saved") } }

		runBlocking { library.toggle(saved[0]) }
		runBlocking { library.toggle(saved[2]) }
		app.waitFor { app.focusedNames().any { it.isNotEmpty() && !it.startsWith("Saved") } }
	}

	@Test
	fun rowBeginsWithItsFirstCardAlsoIfThatArrivedLast() {
		val saved = app.ard.series("Saved", 2)
		val library: SavedItemRepository = app.koin.get()
		app.showRows(MY_LIST, "crime")
		runBlocking { library.toggle(saved[1]) }
		app.start()
		app.assertFocus("Abspielen")
		app.waitFor { app.isShown("Saved 2") }

		runBlocking { library.toggle(saved[0]) }
		app.waitFor { app.isShown("Saved 1") }
		app.press(KEYCODE_DPAD_DOWN)
		app.assertFocus("Saved 1")
	}

	@Test
	fun liveRowStandsFirstWithItsFirstChannel() {
		app.showRows(LIVE_NOW, "crime")
		app.start()
		app.assertFocus("Abspielen")
		app.waitFor { app.isShown("Crime 1") }

		app.press(KEYCODE_DPAD_DOWN)
		app.assertFocus("Show of das_erste")
	}

	@Test
	fun rowsThatArriveLaterDoNotMoveTheFocus() {
		app.zdf.rows = listOf(CatalogRow("drama", "Drama", app.zdf.series("Drama", 5)))
		app.zdf.waiting = CompletableDeferred()
		app.showRows("drama", "crime", "comedy", "history")
		app.start()
		app.assertFocus("Abspielen")
		app.press(KEYCODE_DPAD_DOWN, KEYCODE_DPAD_RIGHT)
		app.assertFocus("Crime 2")

		app.zdf.waiting!!.complete(Unit)
		app.waitFor { app.koin.get<CatalogRepository>().loadedRows().any { it.title == "Drama" } }
		app.compose.mainClock.advanceTimeBy(1_000)
		app.compose.waitForIdle()
		app.assertFocus("Crime 2")
		app.press(KEYCODE_DPAD_UP)
		app.assertFocus("Drama 1")
	}

	@Test
	fun largePictureOnlyChangesAfterARest() {
		app.start()
		app.assertFocus("Abspielen")
		app.press(KEYCODE_DPAD_DOWN)
		app.compose.mainClock.advanceTimeBy(1_000)
		app.loadedPictures.clear()
		app.compose.mainClock.autoAdvance = false

		repeat(6) {
			app.press(KEYCODE_DPAD_RIGHT)
			app.compose.mainClock.advanceTimeBy(100)
		}
		assertTrue(app.loadedPictures.none { it.startsWith("wide") })

		app.compose.mainClock.advanceTimeBy(400)
		app.compose.mainClock.autoAdvance = true
		app.waitFor { app.loadedPictures.any { it.startsWith("wide") } }
		assertEquals(listOf("wide Crime 7"), app.loadedPictures.filter { it.startsWith("wide") })
	}
}

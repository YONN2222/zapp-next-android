package com.yonn2222.zapp.data.profiles

import android.app.Application
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowLog

@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class)
class KidsPinTest {

	private val context = ApplicationProvider.getApplicationContext<Context>()
	private var currentMillis = 1_800_000_000_000

	/** Reads everything from the device again, like after a restart. */
	private fun createPin() = KidsPin(context) { currentMillis }

	@Test
	fun onlyTheRightPinIsAccepted() {
		val pin = createPin()
		assertFalse(pin.isSet.value)
		assertFalse(pin.check("1234"))
		assertFalse(pin.set("123"))
		assertTrue(pin.set("4711"))

		assertTrue(createPin().isSet.value)
		assertTrue(createPin().check("4711"))
		assertFalse(createPin().check("4712"))

		pin.remove()
		assertFalse(createPin().isSet.value)
		assertFalse(createPin().check("4711"))
	}

	@Test
	fun thePinIsNeitherStoredNorLoggedAndNeverLooksTheSame() {
		val pin = createPin()
		pin.set("4711")
		pin.check("4711")
		pin.check("8080")
		val first = stored()
		pin.set("4711")

		val preferences = File(context.applicationInfo.dataDir).walk().filter { it.extension == "xml" }
		assertTrue(preferences.any { it.name == "kids_pin.xml" })
		preferences.forEach { file -> assertFalse(file.name, "4711" in file.readText()) }
		assertFalse(ShadowLog.getLogs().any { "4711" in it.msg.orEmpty() || "8080" in it.msg.orEmpty() })
		assertNotEquals(first["salt"], stored()["salt"])
		assertNotEquals(first["hash"], stored()["hash"])
	}

	@Test
	fun fiveWrongTriesBlockItAlsoAfterARestart() {
		createPin().set("4711")
		repeat(4) { assertFalse(createPin().check("0000")) }
		assertEquals(0, createPin().secondsBlocked())

		createPin().check("0000")
		assertEquals(30, createPin().secondsBlocked())
		currentMillis += 29_000
		assertFalse(createPin().check("4711"))

		currentMillis += 2_000
		assertFalse(createPin().check("0000"))
		assertEquals(60, createPin().secondsBlocked())
		currentMillis += 61_000
		assertTrue(createPin().check("4711"))

		// from the beginning again
		assertFalse(createPin().check("0000"))
		assertEquals(0, createPin().secondsBlocked())
	}

	@Test
	fun theWaitingTimeNeverGetsLongerThanAnHour() {
		val pin = createPin()
		pin.set("4711")

		repeat(40) {
			pin.check("0000")
			currentMillis += pin.secondsBlocked() * 1000L
		}
		pin.check("0000")

		assertEquals(3600, pin.secondsBlocked())
	}

	@Test
	fun aClockThatWasWrongDoesNotLockOutTheParents() {
		createPin().set("4711")
		repeat(5) { createPin().check("0000") }

		// a year back
		currentMillis -= 365L * 24 * 3600 * 1000
		assertEquals(3600, createPin().secondsBlocked())
		currentMillis += 3600 * 1000
		assertTrue(createPin().check("4711"))
	}

	private fun stored() = context.getSharedPreferences("kids_pin", Context.MODE_PRIVATE).all.toMap()
}

package com.yonn2222.zapp.data.profiles

import android.app.Application
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.yonn2222.zapp.data.settings.AppSettings
import com.yonn2222.zapp.ui.main.Destination
import com.yonn2222.zapp.ui.main.routesForIntents
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Every way out of a kids profile. */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class)
class KidsProfileTest {

	private val context = ApplicationProvider.getApplicationContext<Context>()
	private var activeProfile = ActiveProfile(context)
	private var settings = AppSettings(context, activeProfile)
	private var store = createStore()

	private fun createStore() = ProfileStore(activeProfile, settings, KidsPin(context)) {}

	private fun restartApp() {
		activeProfile = ActiveProfile(context)
		settings = AppSettings(context, activeProfile)
		store = createStore()
	}

	private fun openKidsProfile(): Profile {
		store.kidsPin.set("4711")
		val kid = store.create("Mini", "elf", isKids = true)!!
		assertTrue(store.activate(kid.id))
		return kid
	}

	@Test
	fun thereIsNoKidsProfileWithoutAPin() {
		assertNull(store.create("Mini", "elf", isKids = true))
		assertEquals(1, store.profiles.value.size)
	}

	@Test
	fun onlyThePinLeadsOut() {
		val kid = openKidsProfile()
		assertTrue(settings.isKids)

		assertFalse(store.activate(FIRST_PROFILE))
		assertFalse(store.activate(FIRST_PROFILE, pin = "4712"))
		assertFalse(store.activate(FIRST_PROFILE, pin = ""))
		assertEquals(kid.id, store.activeId.value)

		assertTrue(store.activate(FIRST_PROFILE, pin = "4711"))
		assertEquals(FIRST_PROFILE, store.activeId.value)
		assertFalse(settings.isKids)
	}

	@Test
	fun alsoAnotherKidsProfileNeedsThePin() {
		openKidsProfile()
		val other = store.create("Zwei", "red", isKids = true)!!

		assertFalse(store.activate(other.id))
	}

	@Test
	fun tooManyWrongTriesDoNotOpenItEither() {
		val kid = openKidsProfile()
		repeat(5) { store.activate(FIRST_PROFILE, pin = "000$it") }

		assertFalse(store.activate(FIRST_PROFILE, pin = "4711"))
		assertEquals(kid.id, store.activeId.value)
	}

	@Test
	fun theChildCanNotDeleteItsWayOut() {
		val kid = openKidsProfile()

		store.delete(kid.id)
		store.delete(FIRST_PROFILE)

		assertEquals(2, store.profiles.value.size)
		assertEquals(kid.id, store.activeId.value)
		assertTrue(store.kidsPin.isSet.value)
	}

	@Test
	fun aLinkOrNotificationWaitsForThePin() {
		val kid = openKidsProfile()
		val target = AppTarget.Page("my_list")

		store.request(FIRST_PROFILE, target)
		assertEquals(kid.id, store.activeId.value)
		assertNull(store.target.value)
		assertEquals(FIRST_PROFILE, store.requested.value?.profileId)

		// closed without the PIN, so a later change does not open it either
		store.cancelRequest()
		store.activate(FIRST_PROFILE, pin = "4711")
		assertNull(store.target.value)

		store.activate(kid.id)
		store.request(FIRST_PROFILE, target)
		assertFalse(store.activate(FIRST_PROFILE, pin = "0000"))
		assertNull(store.target.value)
		assertTrue(store.activate(FIRST_PROFILE, pin = "4711"))
		assertEquals(target, store.target.value)
		assertNull(store.requested.value)
	}

	@Test
	fun aLinkInTheKidsProfileNeverOpensSettings() {
		assertEquals(listOf(Destination.MyList.route), routesForIntents(isKids = true))
		assertTrue(routesForIntents(isKids = false).size > 1)
	}

	@Test
	fun theChoiceAtTheStartDoesNotLeadAroundThePin() {
		val kid = openKidsProfile()

		restartApp()
		assertTrue(store.isChoosing.value)
		assertTrue(settings.isKids)
		store.request(FIRST_PROFILE)
		assertEquals(kid.id, store.activeId.value)
		assertTrue(store.isChoosing.value)

		store.request(kid.id)
		assertFalse(store.isChoosing.value)
		assertNull(store.requested.value)
	}

	@Test
	fun theLastProfileForAdultsStays() {
		store.kidsPin.set("4711")
		val kid = store.create("Mini", "elf", isKids = true)!!

		assertFalse(store.canDelete(FIRST_PROFILE))
		store.delete(FIRST_PROFILE)
		assertEquals(listOf(FIRST_PROFILE, kid.id), store.profiles.value.map { it.id })

		// nothing turns it into a kids profile
		store.update(FIRST_PROFILE, "Mini", "elf")
		assertFalse(store.profiles.value.first().isKids)

		// with a second one the kids profile never follows a deleted one
		val other = store.create("Lea", "red")!!
		store.delete(FIRST_PROFILE)
		assertEquals(other.id, store.activeId.value)
	}

	@Test
	fun withoutItsPinTheKidsProfileStaysClosed() {
		val kid = openKidsProfile()
		KidsPin(context).remove()

		restartApp()
		assertFalse(store.activate(FIRST_PROFILE))
		assertFalse(store.activate(FIRST_PROFILE, pin = "4711"))
		assertFalse(store.canDelete(kid.id))
		assertEquals(kid.id, store.activeId.value)
	}

	@Test
	fun anAdultSetsALostPinAgainBeforeTheChildGetsItsProfile() {
		val kid = openKidsProfile()
		store.activate(FIRST_PROFILE, pin = "4711")
		KidsPin(context).remove()
		restartApp()

		store.request(kid.id)
		assertEquals(FIRST_PROFILE, store.activeId.value)
		assertEquals(kid.id, store.requested.value?.profileId)

		store.kidsPin.set("1234")
		assertTrue(store.activate(kid.id))
		assertTrue(store.activate(FIRST_PROFILE, pin = "1234"))
	}

	@Test
	fun thePinIsGoneWithTheLastKidsProfile() {
		val kid = openKidsProfile()
		val other = store.create("Zwei", "red", isKids = true)!!
		store.activate(FIRST_PROFILE, pin = "4711")

		store.delete(kid.id)
		assertTrue(store.kidsPin.isSet.value)
		store.delete(other.id)
		assertFalse(store.kidsPin.isSet.value)
	}
}

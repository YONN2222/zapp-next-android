package com.yonn2222.zapp.data.profiles

import android.app.Application
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.yonn2222.zapp.data.settings.AppSettings
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class)
class ProfileStoreTest {

	private val context = ApplicationProvider.getApplicationContext<Context>()
	private val deletedIds = mutableListOf<String>()
	private var activeProfile = ActiveProfile(context)
	private var settings = AppSettings(context, activeProfile)
	private var store = createStore()

	private fun createStore() = ProfileStore(activeProfile, settings, KidsPin(context)) { deletedIds.add(it) }

	private fun restartApp() {
		activeProfile = ActiveProfile(context)
		settings = AppSettings(context, activeProfile)
		store = createStore()
	}

	@Test
	fun thereAreOneToSixProfilesWithShortNames() {
		store.delete(FIRST_PROFILE)
		assertEquals(listOf(FIRST_PROFILE), store.profiles.value.map { it.id })
		assertNull(store.create("  ", store.nextPicture))
		repeat(7) { store.create(" Ein viel zu langer Name für ein Profil", store.nextPicture) }

		assertEquals(6, store.profiles.value.size)
		assertEquals("Ein viel zu langer N", store.profiles.value.last().name)
		assertEquals(PROFILE_PICTURES.take(6), store.profiles.value.map { it.picture })

		val profiles = store.profiles.value
		restartApp()
		assertEquals(profiles, store.profiles.value)
	}

	@Test
	fun changingAProfileKeepsItsNameIfTheNewOneIsEmpty() {
		store.update(FIRST_PROFILE, name = "Lea", picture = "king")
		store.update(FIRST_PROFILE, name = " ", picture = "elf")

		val changed = store.profiles.value.single()
		assertEquals(Profile(FIRST_PROFILE, "Lea", "elf"), changed.copy(change = null))
		// saving without a change is none
		store.update(FIRST_PROFILE, name = "Lea", picture = "elf")
		assertEquals(changed, store.profiles.value.single())
	}

	@Test
	fun everythingEndsBeforeTheNewProfileIsActive() {
		val other = store.create("Lea", "red")!!
		settings.showsHero.set(false)
		val activeWhenLeaving = mutableListOf<String>()
		activeProfile.addLeaveListener { activeWhenLeaving.add(activeProfile.id.value) }

		store.activate(FIRST_PROFILE)
		assertEquals(emptyList<String>(), activeWhenLeaving)
		store.activate(other.id)

		assertEquals(listOf(FIRST_PROFILE), activeWhenLeaving)
		assertEquals(other.id, store.activeId.value)
		assertTrue(settings.showsHero.value.value)
		assertFalse(settings.of(FIRST_PROFILE).showsHero.value.value)

		restartApp()
		assertEquals(other.id, store.activeId.value)
	}

	@Test
	fun aDeletedActiveProfileIsFollowedByTheFirstOneLeft() {
		val other = store.create("Lea", "red")!!
		store.activate(other.id)

		store.delete(other.id)

		assertEquals(FIRST_PROFILE, store.activeId.value)
		assertEquals(listOf(FIRST_PROFILE), store.profiles.value.map { it.id })
		assertEquals(listOf(other.id), deletedIds)
	}

	@Test
	fun severalProfilesHaveToChooseAtTheStart() {
		restartApp()
		assertFalse(store.isChoosing.value)
		store.create("Lea", "red")

		restartApp()
		assertTrue(store.isChoosing.value)
		store.activate(FIRST_PROFILE)
		assertFalse(store.isChoosing.value)

		settings.asksForProfile.set(false)
		restartApp()
		assertFalse(store.isChoosing.value)
	}

	@Test
	fun aNotificationOpensItsTargetInItsProfile() {
		val other = store.create("Lea", "red")!!
		val target = AppTarget.Channel("arte")

		store.request("deleted", target)
		assertNull(store.target.value)

		store.request(other.id, target)
		assertEquals(other.id, store.activeId.value)
		assertEquals(target, store.target.value)
	}

	@Test
	fun aWidgetThatStartsTheAppWaitsForTheChoice() {
		val other = store.create("Lea", "red")!!
		val target = AppTarget.Channel("arte")
		restartApp()

		store.requestInActiveProfile(target)
		assertTrue(store.isChoosing.value)
		assertNull(store.target.value)

		store.request(other.id)
		assertEquals(target, store.target.value)

		store.forgetTarget()
		store.request(FIRST_PROFILE)
		assertNull(store.target.value)
		store.requestInActiveProfile(target)
		assertEquals(target, store.target.value)
	}

	@Test
	fun unreadableListIsKeptAsACopy() {
		store.create("Lea", "red")
		val preferences = androidx.preference.PreferenceManager.getDefaultSharedPreferences(context)
		preferences.edit().putString("profiles", "[broken").commit()

		restartApp()

		assertEquals(1, store.profiles.value.size)
		assertEquals("[broken", preferences.getString("profiles.unreadable", null))
	}
}

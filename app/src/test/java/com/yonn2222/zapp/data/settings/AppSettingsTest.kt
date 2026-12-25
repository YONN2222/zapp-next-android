package com.yonn2222.zapp.data.settings

import android.app.Application
import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit
import androidx.preference.PreferenceManager
import androidx.test.core.app.ApplicationProvider
import com.yonn2222.zapp.data.profiles.ActiveProfile
import com.yonn2222.zapp.data.profiles.FIRST_PROFILE
import com.yonn2222.zapp.data.search.SearchFilter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class)
class AppSettingsTest {

	private val context = ApplicationProvider.getApplicationContext<Context>()
	private val activeProfile by lazy { ActiveProfile(context) }

	private fun createSettings() = AppSettings(context, activeProfile)

	/** Stored by a version without profiles. */
	private fun storeOldSettings(store: SharedPreferences.Editor.() -> Unit) {
		PreferenceManager.getDefaultSharedPreferences(context).edit(action = store)
	}

	@Test
	fun changesSurviveARestart() {
		val order = EntryOrder(listOf("b", "a"), setOf("a"))
		val settings = createSettings()
		settings.homeRows.set(order)
		settings.showsHero.set(false)
		settings.skipSeconds.set(30)
		settings.channelsOff.set(setOf("ndr"))
		settings.cardSize.set(CardSize.Large)

		val restarted = createSettings()

		assertEquals(order, restarted.homeRows.value.value)
		assertEquals(false, restarted.showsHero.value.value)
		assertEquals(30, restarted.skipSeconds.value.value)
		assertEquals(setOf("ndr"), restarted.channelsOff.value.value)
		assertEquals(CardSize.Large, restarted.cardSize.value.value)

		restarted.homeRows.reset()
		assertEquals(EntryOrder(), createSettings().homeRows.value.value)
	}

	@Test
	fun theClassicModeThatWasAStartPageStaysOn() {
		activeProfile.preferences.edit { putString("start_page", "classic") }

		val settings = createSettings()

		assertTrue(settings.isClassic)
		assertEquals(StartPage.Home, settings.startPage.value.value)
		settings.classicMode.set(false)
		assertFalse(createSettings().isClassic)
	}

	@Test
	fun unreadableFilterIsTheDefault() {
		createSettings().searchFilter.set(SearchFilter(setOf("zdf"), maxMinutes = 30))
		assertEquals(SearchFilter(setOf("zdf"), maxMinutes = 30), createSettings().searchFilter.value.value)

		activeProfile.preferences.edit { putString("search_filter", "{broken") }
		assertEquals(SearchFilter(), createSettings().searchFilter.value.value)
	}

	@Test
	fun unknownStoredValuesGiveTheDefault() {
		storeOldSettings {
			putString("card_size", "gigantic")
			putInt("skip_length", 7)
			putString("pref_key_stream_quality_cellular", "8k")
		}

		val settings = createSettings()

		assertEquals(CardSize.Normal, settings.cardSize.value.value)
		assertEquals(10, settings.skipSeconds.value.value)
		assertEquals(null, settings.mobileQuality.value.value)
	}

	@Test
	fun qualitiesOfOlderVersionsAreKept() {
		storeOldSettings {
			putString("pref_key_stream_quality_wifi", "medium")
			putString("pref_key_stream_quality_cellular", "disabled")
		}

		val settings = createSettings()

		assertEquals(StreamQualityBucket.MEDIUM, settings.wifiQuality.value.value)
		assertEquals(StreamQualityBucket.DISABLED, settings.mobileQuality.value.value)
	}

	@Test
	fun oldSettingsGoToTheFirstProfileAndTheOtherOnesStartWithTheDefaults() {
		storeOldSettings {
			putInt("skip_length", 30)
			putBoolean("hero_visible", false)
			putString("glass_look", "solid")
			putBoolean("pref_download_wifi_only", false)
		}
		val settings = createSettings()
		assertEquals(30, settings.skipSeconds.value.value)
		assertEquals(false, settings.showsHero.value.value)

		activeProfile.change("other")
		settings.reload()

		assertEquals(10, settings.skipSeconds.value.value)
		assertEquals(true, settings.showsHero.value.value)
		assertEquals(GlassLook.Solid, settings.glassLook.value.value)
		assertEquals(false, settings.downloadsOnlyOnWifi.value.value)

		settings.skipSeconds.set(15)
		settings.bottomBar.set(EntryOrder(listOf("live", "home")))
		activeProfile.change(FIRST_PROFILE)
		settings.reload()

		assertEquals(30, settings.skipSeconds.value.value)
		assertEquals(listOf("live", "home"), settings.bottomBar.value.value.keys)
	}

	/** Every value of the device has to stay when the others move to the first profile. */
	@Test
	fun settingsOfTheDeviceStayWhereTheyAre() {
		with(createSettings()) {
			cardSize.set(CardSize.Large)
			showsCardTitles.set(false)
			glassLook.set(GlassLook.Clear)
			wifiQuality.set(StreamQualityBucket.LOWEST)
			mobileQuality.set(StreamQualityBucket.LOWEST)
			downloadsOnlyOnWifi.set(false)
			downloadsToSdCard.set(false)
			bottomBar.set(EntryOrder(listOf("live"), setOf("search")))
		}

		moveOldSettings(context, activeProfile.preferences)

		with(createSettings()) {
			assertEquals(CardSize.Large, cardSize.value.value)
			assertEquals(false, showsCardTitles.value.value)
			assertEquals(GlassLook.Clear, glassLook.value.value)
			assertEquals(StreamQualityBucket.LOWEST, wifiQuality.value.value)
			assertEquals(StreamQualityBucket.LOWEST, mobileQuality.value.value)
			assertEquals(false, downloadsOnlyOnWifi.value.value)
			assertEquals(false, downloadsToSdCard.value.value)
			assertEquals(EntryOrder(listOf("live"), setOf("search")), bottomBar.value.value)
		}
	}

	@Test
	fun channelsKeepTheOrderOfOlderVersions() {
		context.getSharedPreferences("ZAPP_SHARED_PREFERENCES", Context.MODE_PRIVATE).edit {
			putString("PREF_KEY_CHANNEL_ORDER", """["zdf","das_erste"]""")
			putString("PREF_KEY_CHANNELS_NOT_VISIBLE", """["zdf"]""")
		}

		assertEquals(EntryOrder(listOf("zdf", "das_erste"), setOf("zdf")), createSettings().channels.value.value)
	}
}

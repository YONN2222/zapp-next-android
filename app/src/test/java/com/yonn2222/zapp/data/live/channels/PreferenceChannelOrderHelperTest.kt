package com.yonn2222.zapp.data.live.channels

import android.content.Context
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.test.core.app.ApplicationProvider
import com.yonn2222.zapp.AutoCloseKoinTest
import com.yonn2222.zapp.R
import com.yonn2222.zapp.data.profiles.activeProfilePreferences
import com.yonn2222.zapp.data.settings.PreferenceHelper
import kotlin.test.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class PreferenceChannelOrderHelperTest : AutoCloseKoinTest() {

	private val context = ApplicationProvider.getApplicationContext<Context>()
	private lateinit var preferenceChannelOrderHelper: PreferenceChannelOrderHelper

	@Before
	fun setup() {
		preferenceChannelOrderHelper = PreferenceChannelOrderHelper(context)
	}

	@Test
	fun testChannelAddedAndRemovedAfterSorting() {
		save("PREF_KEY_CHANNEL_ORDER", "2", "1", "0")

		val unsortedList = listOf(
			getDummyChannel(2),
			getDummyChannel(3),
			getDummyChannel(1),
		)

		val sorted = preferenceChannelOrderHelper.sortChannelList(unsortedList)

		assertEquals(
			listOf(
				getDummyChannel(2),
				getDummyChannel(1),
				getDummyChannel(3),
			),
			sorted
		)
	}

	@Test
	fun hiddenChannelsAreLeftOut() {
		save("PREF_KEY_CHANNELS_NOT_VISIBLE", "1")

		assertEquals(
			listOf(getDummyChannel(0), getDummyChannel(2)),
			preferenceChannelOrderHelper.sortChannelList(List(3, ::getDummyChannel))
		)
	}

	private fun save(key: String, vararg ids: String) {
		PreferenceHelper(activeProfilePreferences(context)).saveList(key, ids.toList())
	}

	private fun getDummyChannel(number: Int): ChannelModel {
		return ChannelModel(
			id = number.toString(),
			name = number.toString(),
			subtitle = null,
			drawableId = R.drawable.channel_logo_br,
			streamUrl = "https://example.com/${number}",
			color = Color.Red.toArgb(),
		)
	}
}

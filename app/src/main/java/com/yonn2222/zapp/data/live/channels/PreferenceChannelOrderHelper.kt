package com.yonn2222.zapp.data.live.channels

import android.content.Context
import com.yonn2222.zapp.data.profiles.activeProfilePreferences
import com.yonn2222.zapp.data.settings.PreferenceHelper

/**
 * Sorts the channels like the user, see `channels` in AppSettings.
 */
class PreferenceChannelOrderHelper(private val context: Context) {

	companion object {
		private const val PREF_KEY_CHANNEL_ORDER = "PREF_KEY_CHANNEL_ORDER"
		private const val PREF_KEY_CHANNELS_NOT_VISIBLE = "PREF_KEY_CHANNELS_NOT_VISIBLE"
	}

	/** The profile can change. */
	private val preferenceHelper
		get() = PreferenceHelper(activeProfilePreferences(context))

	/** @return without the channels the user has hidden */
	fun sortChannelList(channels: List<ChannelModel>): List<ChannelModel> {
		val hiddenIds = preferenceHelper.loadList(PREF_KEY_CHANNELS_NOT_VISIBLE).orEmpty()
		return loadOrder(channels).filterNot { it.id in hiddenIds }
	}

	private fun loadOrder(channels: List<ChannelModel>): List<ChannelModel> {
		val sortedChannelIds = preferenceHelper.loadList(PREF_KEY_CHANNEL_ORDER)
			?: return channels // have never been saved before

		return channels.sortedBy {
			val sortIndex = sortedChannelIds.indexOf(it.id)
			if (sortIndex == -1) Int.MAX_VALUE else sortIndex
		}
	}
}

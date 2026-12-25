package com.yonn2222.zapp.data.settings

import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit
import androidx.preference.PreferenceManager

private val DEVICE_KEYS = setOf(
	"card_size", "card_titles", "glass_look", "pref_key_stream_quality_wifi", "pref_key_stream_quality_cellular",
	"pref_download_wifi_only", "pref_key_download_to_sd_card", "bottom_bar", "bottom_bar_hidden"
)

/** Before the app had profiles, the settings of the user were stored together with those of the device. */
fun moveOldSettings(context: Context, profile: SharedPreferences) {
	moveValues(PreferenceManager.getDefaultSharedPreferences(context), profile)
	moveValues(listPreferences(context), profile)
}

private fun moveValues(old: SharedPreferences, profile: SharedPreferences) {
	val values = old.all.filterKeys { it !in DEVICE_KEYS }

	// has to be on the disk before the old values are removed
	profile.edit(commit = true) {
		values.forEach { (key, value) ->
			when (value) {
				is Boolean -> putBoolean(key, value)
				is Int -> putInt(key, value)
				is Long -> putLong(key, value)
				is Float -> putFloat(key, value)
				is String -> putString(key, value)
			}
		}
	}
	old.edit { values.keys.forEach { remove(it) } }
}

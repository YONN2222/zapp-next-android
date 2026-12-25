package com.yonn2222.zapp.data.settings

import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken

/** Lists of the device. The name is older than the profiles. */
internal fun listPreferences(context: Context): SharedPreferences {
	return context.getSharedPreferences("ZAPP_SHARED_PREFERENCES", Context.MODE_PRIVATE)
}

/** Stores lists of texts. */
internal class PreferenceHelper(private val preferences: SharedPreferences) {

	private val gson = Gson()

	fun saveList(key: String, list: List<String>) {
		preferences.edit { putString(key, gson.toJson(list)) }
	}

	fun loadList(key: String): List<String>? {
		return gson.fromJson(preferences.getString(key, null), object : TypeToken<List<String>?>() {}.type)
	}
}

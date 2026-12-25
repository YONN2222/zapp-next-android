package com.yonn2222.zapp.data.profiles

import android.content.Context
import android.content.SharedPreferences
import android.os.Build
import androidx.core.content.edit
import androidx.preference.PreferenceManager
import com.google.gson.Gson
import com.google.gson.JsonParseException
import com.google.gson.reflect.TypeToken
import com.yonn2222.zapp.R
import com.yonn2222.zapp.data.settings.moveOldSettings
import java.util.concurrent.CopyOnWriteArraySet
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import timber.log.Timber

/** Owns everything that was saved before the app had profiles. */
const val FIRST_PROFILE = "first"

private const val ACTIVE_PROFILE = "active_profile"
private const val PROFILES = "profiles"

/**
 * The only place that knows whose data the app shows. Everybody can read it, but only [ProfileStore]
 * changes it, because it knows the rules.
 */
class ActiveProfile(private val context: Context) {

	private val devicePreferences = PreferenceManager.getDefaultSharedPreferences(context)
	private val gson = Gson()
	private val leaveListeners = CopyOnWriteArraySet<() -> Unit>()

	init {
		if (!devicePreferences.contains(ACTIVE_PROFILE)) {
			moveOldSettings(context, profilePreferences(context, FIRST_PROFILE))
			devicePreferences.edit { putString(ACTIVE_PROFILE, FIRST_PROFILE) }
		}
	}

	private val _profiles = MutableStateFlow(loadProfiles())

	/** Never empty. */
	val profiles: StateFlow<List<Profile>> = _profiles

	private val _id = MutableStateFlow(loadId())

	val id: StateFlow<String> = _id

	/** Settings of the profile. Never keep them, the profile can change. */
	val preferences: SharedPreferences
		get() = preferencesOf(id.value)

	fun preferencesOf(profileId: String): SharedPreferences = profilePreferences(context, profileId)

	fun isKids(profileId: String): Boolean = profiles.value.find { it.id == profileId }?.isKids == true

	/** For notifications, null as long as there is only one profile. */
	fun nameToShow(profileId: String): String? {
		return profiles.value.takeIf { it.size > 1 }?.find { it.id == profileId }?.name
	}

	/** @param listener ends everything that plays or loads, while the old profile is still the active one */
	fun addLeaveListener(listener: () -> Unit) {
		leaveListeners.add(listener)
	}

	fun removeLeaveListener(listener: () -> Unit) {
		leaveListeners.remove(listener)
	}

	fun change(profileId: String) {
		if (profileId == id.value) {
			return
		}

		leaveListeners.forEach { it() }
		// at once, so ending the app right now does not bring the old profile back
		devicePreferences.edit(commit = true) { putString(ACTIVE_PROFILE, profileId) }
		_id.value = profileId
	}

	fun save(profiles: List<Profile>) {
		devicePreferences.edit { putString(PROFILES, gson.toJson(profiles)) }
		_profiles.value = profiles
	}

	fun deletePreferences(profileId: String) {
		preferencesOf(profileId).edit(commit = true) { clear() }

		// older versions keep an empty file
		if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
			context.deleteSharedPreferences(preferencesName(profileId))
		}
	}

	private fun loadProfiles(): List<Profile> {
		val stored = devicePreferences.getString(PROFILES, null)
		val profiles: List<Profile>? = try {
			gson.fromJson(stored, object : TypeToken<List<Profile>>() {}.type)
		} catch (e: JsonParseException) {
			Timber.w(e, "could not read the profiles")
			devicePreferences.edit { putString("$PROFILES.unreadable", stored) }
			null
		}

		return profiles.orEmpty().ifEmpty { listOf(Profile(FIRST_PROFILE, context.getString(R.string.my_profile))) }
	}

	private fun loadId(): String {
		val id = devicePreferences.getString(ACTIVE_PROFILE, null)
		return profiles.value.find { it.id == id }?.id ?: profiles.value.first().id
	}
}

/** For code that only has a context. */
fun activeProfilePreferences(context: Context): SharedPreferences {
	val devicePreferences = PreferenceManager.getDefaultSharedPreferences(context)
	return profilePreferences(context, devicePreferences.getString(ACTIVE_PROFILE, null) ?: FIRST_PROFILE)
}

private fun profilePreferences(context: Context, profileId: String): SharedPreferences {
	return context.getSharedPreferences(preferencesName(profileId), Context.MODE_PRIVATE)
}

private fun preferencesName(profileId: String) = "profile_$profileId"

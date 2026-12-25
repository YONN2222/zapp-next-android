package com.yonn2222.zapp.data.settings

import android.content.SharedPreferences
import androidx.core.content.edit
import com.google.gson.JsonParseException
import com.google.gson.reflect.TypeToken
import com.yonn2222.zapp.data.sharedGson
import com.yonn2222.zapp.data.sync.EntryChange
import com.yonn2222.zapp.data.sync.ListChanges
import java.lang.reflect.Type
import timber.log.Timber

/**
 * Creates settings that are stored in the same place. A stored value that is not known any more
 * counts as the default.
 *
 * @param preferences where they are now, this can change
 * @param listPreferences the same for lists
 */
internal class SettingsStorage(
	private val preferences: () -> SharedPreferences,
	private val listPreferences: () -> SharedPreferences = preferences
) {

	private val settings = mutableListOf<Setting<*>>()

	fun reload() = settings.forEach { it.reload() }

	fun switch(key: String, default: Boolean) = create(
		default,
		key,
		load = { preferences().getBoolean(key, default) },
		save = { preferences().edit { putBoolean(key, it) } }
	)

	fun number(key: String, default: Int, choices: List<Int>) = create(
		default,
		key,
		load = { preferences().getInt(key, default).takeIf { it in choices } ?: default },
		save = { preferences().edit { putInt(key, it) } }
	)

	fun <T : Enum<T>> choice(key: String, default: T): Setting<T> {
		val choices = default.declaringJavaClass.enumConstants!!.toList()

		return create(
			default,
			key,
			load = { loadChoice(key, choices) ?: default },
			save = { preferences().edit { putString(key, it.name.lowercase()) } }
		)
	}

	/** Null as long as the user has not decided. */
	fun <T : Enum<T>> undecidedChoice(key: String, choices: List<T>): Setting<T?> = create(
		default = null,
		key,
		load = { loadChoice(key, choices) },
		save = { preferences().edit { putString(key, it?.name?.lowercase()) } }
	)

	/** @param onChange gets the old and the new value */
	fun <T> json(key: String, default: T, type: Type, onChange: (T, T) -> Unit = { _, _ -> }): Setting<T> = create(
		default,
		key,
		load = { loadJson(key, default, type) },
		save = {
			onChange(loadJson(key, default, type), it)
			preferences().edit { putString(key, sharedGson.toJson(it, type)) }
		}
	)

	private fun <T> loadJson(key: String, default: T, type: Type): T {
		val stored = preferences().getString(key, null)

		return try {
			sharedGson.fromJson<T>(stored, type) ?: default
		} catch (e: JsonParseException) {
			Timber.w(e, "could not read setting %s", key)
			// the next change writes over it
			preferences().edit { putString("$key.unreadable", stored) }
			default
		}
	}

	/** Belongs to a setting that is a list, see [com.yonn2222.zapp.data.sync.note]. */
	fun listChanges(key: String): ListChanges =
		json(key, emptyMap(), object : TypeToken<Map<String, EntryChange>>() {}.type)

	fun keySet(key: String): Setting<Set<String>> = create(
		default = emptySet(),
		key,
		storage = listPreferences,
		load = { loadList(key).toSet() },
		save = { saveList(key, it.toList()) }
	)

	fun entryOrder(orderKey: String, hiddenKey: String): Setting<EntryOrder> = create(
		default = EntryOrder(),
		// both are always saved together
		orderKey,
		storage = listPreferences,
		load = { EntryOrder(loadList(orderKey), loadList(hiddenKey).toSet()) },
		save = {
			saveList(orderKey, it.keys)
			saveList(hiddenKey, it.hiddenKeys.toList())
		}
	)

	private fun <T> create(
		default: T,
		key: String,
		storage: () -> SharedPreferences = preferences,
		load: () -> T,
		save: (T) -> Unit
	): Setting<T> {
		return Setting(default, load, checkStored = { storage().contains(key) }, save).also { settings.add(it) }
	}

	private fun <T : Enum<T>> loadChoice(key: String, choices: List<T>): T? {
		val name = preferences().getString(key, null)
		return choices.find { it.name.equals(name, ignoreCase = true) }
	}

	private fun loadList(key: String): List<String> = PreferenceHelper(listPreferences()).loadList(key).orEmpty()

	private fun saveList(key: String, list: List<String>) = PreferenceHelper(listPreferences()).saveList(key, list)
}

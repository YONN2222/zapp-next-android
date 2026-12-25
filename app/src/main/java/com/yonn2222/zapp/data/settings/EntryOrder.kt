package com.yonn2222.zapp.data.settings

/**
 * Order of a list the user can arrange, for example the rows of home.
 *
 * The functions need the keys of all entries in their default order, because entries can be added
 * or disappear with an update of the app.
 */
data class EntryOrder(val keys: List<String> = emptyList(), val hiddenKeys: Set<String> = emptySet()) {

	/** Entries that are new since the user has arranged the list appear at their default place. */
	fun allKeys(defaults: List<String>): List<String> {
		val sortedKeys = keys.filter { it in defaults }.distinct().toMutableList()

		defaults.forEachIndexed { index, key ->
			if (key !in sortedKeys) {
				val previousKey = defaults.getOrNull(index - 1)
				sortedKeys.add(sortedKeys.indexOf(previousKey) + 1, key)
			}
		}

		return sortedKeys
	}

	fun visibleKeys(defaults: List<String>): List<String> = allKeys(defaults) - hiddenKeys

	/** @return false if hiding it would leave less than [minVisible] entries */
	fun canToggle(key: String, defaults: List<String>, minVisible: Int): Boolean {
		return key in hiddenKeys || visibleKeys(defaults).size > minVisible
	}

	fun toggle(key: String): EntryOrder {
		return copy(hiddenKeys = if (key in hiddenKeys) hiddenKeys - key else hiddenKeys + key)
	}

	/** Moves an entry to the place of another one. */
	fun move(key: String, targetKey: String, defaults: List<String>): EntryOrder {
		val sortedKeys = allKeys(defaults).toMutableList()
		val targetIndex = sortedKeys.indexOf(targetKey)
		sortedKeys.remove(key)
		sortedKeys.add(targetIndex, key)

		return copy(keys = sortedKeys)
	}

	/** @param distance -1 for one place up, 1 for one place down */
	fun moveBy(key: String, distance: Int, defaults: List<String>): EntryOrder {
		val sortedKeys = allKeys(defaults)
		val targetKey = sortedKeys.getOrNull(sortedKeys.indexOf(key) + distance) ?: return this

		return move(key, targetKey, defaults)
	}
}

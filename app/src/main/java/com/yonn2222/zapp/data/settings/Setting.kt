package com.yonn2222.zapp.data.settings

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/** One value the user can change. It is saved at once and everyone who collects [value] gets it. */
class Setting<T>(
	private val default: T,
	private val load: () -> T,
	private val checkStored: () -> Boolean = { true },
	private val save: (T) -> Unit
) {

	private val _value = MutableStateFlow(load())
	val value: StateFlow<T> = _value

	/** False as long as the user has not changed it. */
	val isStored: Boolean
		get() = checkStored()

	fun set(value: T) {
		_value.value = value
		save(value)
	}

	fun reset() = set(default)

	/** The stored value has changed, for example because it now belongs to another profile. */
	fun reload() {
		_value.value = load()
	}
}

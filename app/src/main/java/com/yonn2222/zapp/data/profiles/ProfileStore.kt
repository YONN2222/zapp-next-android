package com.yonn2222.zapp.data.profiles

import com.yonn2222.zapp.data.settings.AppSettings
import com.yonn2222.zapp.data.sync.EntryChange
import java.util.UUID
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/** Creates, changes, deletes and opens profiles. Only used on the main thread. */
class ProfileStore(
	private val activeProfile: ActiveProfile,
	private val settings: AppSettings,
	val kidsPin: KidsPin,

	/** Deletes everything a profile has stored. */
	private val deleteData: (profileId: String) -> Unit
) {

	/** A profile somebody wants to open and what to open there. */
	class Request(val profileId: String, val target: AppTarget?)

	val profiles: StateFlow<List<Profile>> = activeProfile.profiles
	val activeId: StateFlow<String> = activeProfile.id

	private val _isChoosing = MutableStateFlow(profiles.value.size > 1 && settings.asksForProfile.value.value)

	/** After a cold start with several profiles, until somebody has said who is watching. */
	val isChoosing: StateFlow<Boolean> = _isChoosing

	private val _requested = MutableStateFlow<Request?>(null)

	/** Waits for the PIN, because a kids profile is active, or for a new one, because there is none. */
	val requested: StateFlow<Request?> = _requested

	private val _target = MutableStateFlow<AppTarget?>(null)

	/** What to open now, its profile is already the active one. */
	val target: StateFlow<AppTarget?> = _target

	/** Of a widget that has started the app, until somebody has said who is watching. */
	private var targetAfterChoice: AppTarget? = null

	fun isKids(id: String): Boolean = activeProfile.isKids(id)

	/** The first picture nobody has. */
	val nextPicture: String
		get() = PROFILE_PICTURES.find { picture -> profiles.value.none { it.picture == picture } } ?: PROFILE_PICTURES[0]

	/** @return null if there is no room for another one, the name is empty or a kids profile could be left without a PIN */
	fun create(name: String, picture: String, isKids: Boolean = false): Profile? {
		return if (isKids && !kidsPin.isSet.value) null else add(name, picture, isKids, EntryChange(0).next())
	}

	/** A kids profile from another device stays locked until there is a PIN, see [needsNewPin]. */
	fun createSynced(name: String, picture: String, isKids: Boolean, change: EntryChange): Profile? {
		return add(name, picture, isKids, change)
	}

	private fun add(name: String, picture: String, isKids: Boolean, change: EntryChange): Profile? {
		val validName = validName(name)
		if (validName == null || profiles.value.size >= MAX_PROFILES) {
			return null
		}

		val profile = Profile(UUID.randomUUID().toString(), validName, picture, isKids, change)
		activeProfile.save(profiles.value + profile)
		return profile
	}

	/** An empty name keeps the old one. */
	fun update(id: String, name: String, picture: String) {
		val old = profiles.value.find { it.id == id } ?: return
		val new = old.copy(name = validName(name) ?: old.name, picture = picture)

		if (new != old) {
			replace(new.copy(change = (old.change ?: EntryChange(0)).next()))
		}
	}

	/** The same with the time at which another device has done it. */
	fun updateSynced(id: String, name: String, picture: String, change: EntryChange) {
		val old = profiles.value.find { it.id == id } ?: return
		replace(old.copy(name = validName(name) ?: old.name, picture = picture, change = change))
	}

	private fun replace(profile: Profile) {
		activeProfile.save(profiles.value.map { if (it.id == profile.id) profile else it })
	}

	/**
	 * The last one that is not a kids profile stays, because a kids profile has no settings. And nobody
	 * deletes the way out of a kids profile.
	 */
	fun canDelete(id: String): Boolean {
		return profiles.value.any { it.id != id && !it.isKids } && !settings.isKids
	}

	/** Deletes the profile with all its data. */
	fun delete(id: String) {
		if (canDelete(id)) {
			remove(id)
		}
	}

	/**
	 * Another device has deleted it. Nobody loses the profile that is open or the last one for adults.
	 *
	 * @return false if it stays
	 */
	fun deleteSynced(id: String): Boolean {
		val isNeeded = id == activeId.value || profiles.value.none { it.id != id && !it.isKids }
		if (!isNeeded) {
			remove(id)
		}
		return !isNeeded
	}

	private fun remove(id: String) {
		val others = profiles.value.filter { it.id != id }
		if (id == activeId.value) {
			open(others.first { !it.isKids }.id)
		}
		activeProfile.save(others)
		if (others.none { it.isKids }) {
			kidsPin.remove()
		}
		deleteData(id)
	}

	/** Leaving a kids profile needs the PIN. If it got lost, there is no way out, as if it was forgotten. */
	fun needsPin(id: String): Boolean = settings.isKids && id != activeId.value

	/** The PIN does not move to a new device, so an adult sets it again before a child gets its profile. */
	fun needsNewPin(id: String): Boolean = !settings.isKids && activeProfile.isKids(id) && !kidsPin.isSet.value

	/** Opens a profile and something in it, also for notifications. If it needs the PIN, our panel asks for it. */
	fun request(id: String, target: AppTarget? = null) {
		if (profiles.value.none { it.id == id }) {
			return
		}

		_requested.value = Request(id, target)
		if (!needsPin(id) && !needsNewPin(id)) {
			activate(id)
		}
	}

	/** For widgets, which show what belongs to the active profile. */
	fun requestInActiveProfile(target: AppTarget) {
		if (isChoosing.value) targetAfterChoice = target else request(activeId.value, target)
	}

	fun cancelRequest() {
		_requested.value = null
	}

	fun forgetTarget() {
		_target.value = null
	}

	/** @return false if the PIN is missing or wrong. There is no other way to change the profile. */
	fun activate(id: String, pin: String? = null): Boolean {
		val isLocked = needsNewPin(id) || (needsPin(id) && (pin == null || !kidsPin.check(pin)))
		if (profiles.value.none { it.id == id } || isLocked) {
			return false
		}

		val target = _requested.value?.takeIf { it.profileId == id }?.target ?: targetAfterChoice
		targetAfterChoice = null
		_requested.value = null
		_isChoosing.value = false
		open(id)
		_target.value = target
		return true
	}

	/** What plays or loads ends first, so its position still goes to the old profile. */
	private fun open(id: String) {
		if (id != activeId.value) {
			activeProfile.change(id)
			settings.reload()
		}
	}

	private fun validName(name: String): String? = name.trim().take(MAX_PROFILE_NAME_LENGTH).trim().ifEmpty { null }
}

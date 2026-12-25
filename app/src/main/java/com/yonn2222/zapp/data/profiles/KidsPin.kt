package com.yonn2222.zapp.data.profiles

import android.content.Context
import android.util.Base64
import androidx.core.content.edit
import java.security.MessageDigest
import java.security.SecureRandom
import kotlin.math.ceil
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

const val PIN_LENGTH = 4

private const val FREE_TRIES = 5
private const val SALT_BYTES = 16
private val FIRST_WAIT = 30.seconds
private val LONGEST_WAIT = 60.minutes

private const val SALT = "salt"
private const val HASH = "hash"
private const val FAILURES = "failures"
private const val BLOCKED_UNTIL = "blocked_until"

/** The PIN that guards the way out of a kids profile, one for the whole device. Only its salted hash is stored. */
class KidsPin(context: Context, private val currentMillis: () -> Long = System::currentTimeMillis) {

	private val preferences = context.getSharedPreferences("kids_pin", Context.MODE_PRIVATE)
	private val _isSet = MutableStateFlow(preferences.contains(HASH))

	val isSet: StateFlow<Boolean> = _isSet

	/** @return false if it could not be stored */
	fun set(pin: String): Boolean {
		if (pin.length != PIN_LENGTH) {
			return false
		}

		val salt = ByteArray(SALT_BYTES).also { SecureRandom().nextBytes(it) }
		val isStored = preferences.edit().clear()
			.putString(SALT, Base64.encodeToString(salt, Base64.NO_WRAP))
			.putString(HASH, hash(pin, salt))
			.commit()
		_isSet.value = preferences.contains(HASH)
		return isStored
	}

	/** Counts wrong tries, also over a restart of the app. Always false while it is blocked. */
	fun check(pin: String): Boolean {
		val salt = preferences.getString(SALT, null)
		val storedHash = preferences.getString(HASH, null)
		if (salt == null || storedHash == null || secondsBlocked() > 0) {
			return false
		}

		if (MessageDigest.isEqual(hash(pin, Base64.decode(salt, Base64.NO_WRAP)).toByteArray(), storedHash.toByteArray())) {
			preferences.edit { remove(FAILURES).remove(BLOCKED_UNTIL) }
			return true
		}

		countFailure()
		return false
	}

	/** @return 0 if the PIN can be entered */
	fun secondsBlocked(): Int {
		val longest = LONGEST_WAIT.inWholeMilliseconds
		var millis = preferences.getLong(BLOCKED_UNTIL, 0) - currentMillis()

		if (millis > longest) {
			// the clock was wrong and has been corrected, that must not lock out the parents
			preferences.edit(commit = true) { putLong(BLOCKED_UNTIL, currentMillis() + longest) }
			millis = longest
		}
		return ceil(millis.coerceAtLeast(0) / 1000.0).toInt()
	}

	fun remove() {
		preferences.edit(commit = true) { clear() }
		_isSet.value = false
	}

	/** 30 seconds after the last free try, then twice as long after every further one. */
	private fun countFailure() {
		val failures = preferences.getInt(FAILURES, 0) + 1
		val doublings = failures - FREE_TRIES

		// at once, so ending the app does not give another try
		preferences.edit(commit = true) {
			putInt(FAILURES, failures)
			if (doublings >= 0) {
				val wait = (FIRST_WAIT * (1 shl doublings.coerceAtMost(10))).coerceAtMost(LONGEST_WAIT)
				putLong(BLOCKED_UNTIL, currentMillis() + wait.inWholeMilliseconds)
			}
		}
	}

	private fun hash(pin: String, salt: ByteArray): String {
		val digest = MessageDigest.getInstance("SHA-256").digest(salt + pin.toByteArray())
		return Base64.encodeToString(digest, Base64.NO_WRAP)
	}
}

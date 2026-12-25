package com.yonn2222.zapp.data.profiles

import androidx.annotation.Keep
import com.yonn2222.zapp.data.sync.EntryChange

const val MAX_PROFILES = 6
const val MAX_PROFILE_NAME_LENGTH = 20

/** Names of all pictures in the order they are offered, the same as in the iOS app. */
val PROFILE_PICTURES = listOf(
	"blue", "red", "green", "yellow", "turquoise", "orange", "white", "black",
	"king", "dj", "detective", "astronaut", "monster", "night_owl", "popcorn", "pirate", "elf", "gamer", "summer", "in_love"
)

/** One of the people who use the app on this device. */
@Keep
data class Profile(
	val id: String,
	val name: String,
	val picture: String = PROFILE_PICTURES[0],

	/** Only shows content for children and is only left with the PIN. Never changes. */
	val isKids: Boolean = false,

	/** Of the name and the picture, null if they never were. */
	val change: EntryChange? = null
)

package com.yonn2222.zapp.data.settings

import androidx.annotation.Keep

/** How the rows of the classic mode look. */
@Keep
enum class ClassicLook {
	Compact,
	Normal,
	WithPicture
}

/** What the rows of the classic mode show below the title. */
enum class ClassicFact(val isShownByDefault: Boolean = true) {
	Channel,
	Topic,
	Date,
	Duration,
	Description(isShownByDefault = false)
}

/** What a tap on a row of the classic mode does. */
@Keep
enum class ClassicTap {
	Details,
	Play
}

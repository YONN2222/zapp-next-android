package com.yonn2222.zapp.ui.theme

import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.unit.dp

object KinoShapes {
	/** Posters, episode images and everything else that looks like an app icon. */
	val Cover = RoundedCornerShape(14.dp)

	/** Letters on televisions. */
	val Key = RoundedCornerShape(10.dp)

	/** Panels and messages. */
	val Panel = RoundedCornerShape(28.dp)

	/** Buttons, chips and bars. A circle if width and height are the same. */
	val Capsule = CircleShape
}

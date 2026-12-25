package com.yonn2222.zapp.ui.theme

import android.content.res.Configuration
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalConfiguration

/** Used from the sofa with a remote control. */
@Composable
fun isTelevision(): Boolean {
	val type = LocalConfiguration.current.uiMode and Configuration.UI_MODE_TYPE_MASK
	return type == Configuration.UI_MODE_TYPE_TELEVISION
}

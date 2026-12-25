package com.yonn2222.zapp.ui.components

import android.content.Context
import android.provider.Settings
import android.view.accessibility.AccessibilityManager
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.getSystemService

/** @return false if nothing should move by itself, because of a system setting or a screen reader */
@Composable
fun allowsMovingContent(): Boolean {
	val context = LocalContext.current
	return remember(context) { !isMotionReduced(context) && !isScreenReaderOn(context) }
}

private fun isMotionReduced(context: Context): Boolean {
	return Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
}

fun isScreenReaderOn(context: Context): Boolean {
	return context.getSystemService<AccessibilityManager>()?.isTouchExplorationEnabled == true
}

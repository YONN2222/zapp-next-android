package com.yonn2222.zapp.ui.theme

import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.union
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.yonn2222.zapp.ui.television.LocalTelevisionMargin

object KinoSpacing {
	/** In landscape the buttons of the system or the camera can be at one side. Both sides stay equal. */
	val PageMargin: Dp
		@Composable get() = sideOfSystem() + when {
			isTelevision() -> LocalTelevisionMargin.current
			isWideScreen() -> 32.dp
			else -> 18.dp
		}

	val BetweenItems = 10.dp
	val AboveRow = 24.dp

	/** Free space at the end of a page, so the floating bottom bar never hides the last row. */
	val BelowPage = 96.dp
}

@Composable
private fun sideOfSystem(): Dp {
	val space = WindowInsets.systemBars.union(WindowInsets.displayCutout).asPaddingValues()
	return maxOf(space.calculateLeftPadding(LayoutDirection.Ltr), space.calculateRightPadding(LayoutDirection.Ltr))
}

/** Tablets, unfolded foldables and phones in landscape. */
@Composable
fun isWideScreen(): Boolean = LocalWindowInfo.current.containerDpSize.width >= 600.dp

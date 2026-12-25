package com.yonn2222.zapp.ui.components

import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.yonn2222.zapp.ui.theme.KinoSpacing
import com.yonn2222.zapp.ui.theme.isTelevision

/** Televisions have their rail at the side, but some of them cut off the edges of the picture. */
private val TELEVISION_SPACE = 27.dp

/** Space at the end of a scrolling page, so the floating bottom bar never hides the last row. */
@Composable
fun bottomBarSpace(): Dp {
	if (isTelevision()) {
		return TELEVISION_SPACE
	}
	return KinoSpacing.BelowPage + WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
}

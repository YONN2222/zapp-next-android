package com.yonn2222.zapp.ui.components

import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.statusBars
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity

/** Keeps the time readable on pages without a header, also when a white button scrolls below it. */
@Composable
fun Modifier.statusBarShade(): Modifier {
	val shadeHeight = WindowInsets.statusBars.getTop(LocalDensity.current) * 1.5f
	val shade = Brush.verticalGradient(
		0f to Color.Black.copy(alpha = 0.75f),
		0.65f to Color.Black.copy(alpha = 0.6f),
		1f to Color.Transparent,
		endY = shadeHeight
	)

	return drawWithContent {
		drawContent()
		drawRect(shade, size = size.copy(height = shadeHeight))
	}
}

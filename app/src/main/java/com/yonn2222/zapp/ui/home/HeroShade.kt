package com.yonn2222.zapp.ui.home

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.yonn2222.zapp.ui.components.headerSpace

/** Chips below the header and some space, where the shade ends. */
private val SHADE_BELOW_HEADER = 100.dp

/**
 * Darkens the image where texts lie on it, so they are readable on bright images too.
 *
 * @param clearUntil part of the image height after which it fades to black
 * @param darkensStart for texts on the left half
 */
@Composable
fun HeroShade(imageHeight: Dp, clearUntil: Float, darkensStart: Boolean = false) {
	val topHeight = headerSpace() + SHADE_BELOW_HEADER

	Spacer(
		Modifier
			.fillMaxSize()
			.drawBehind {
				val top = Brush.verticalGradient(
					0f to Color.Black.copy(alpha = 0.7f),
					0.45f to Color.Black.copy(alpha = 0.6f),
					1f to Color.Transparent,
					endY = topHeight.toPx()
				)
				val start = Brush.horizontalGradient(
					0f to Color.Black.copy(alpha = 0.7f),
					0.6f to Color.Transparent
				)
				val bottom = Brush.verticalGradient(
					0f to Color.Transparent,
					1f to Color.Black,
					startY = imageHeight.toPx() * clearUntil,
					endY = imageHeight.toPx() * 0.99f
				)

				drawRect(top, size = Size(size.width, topHeight.toPx()))
				if (darkensStart) drawRect(start)
				drawRect(bottom)
			}
	)
}

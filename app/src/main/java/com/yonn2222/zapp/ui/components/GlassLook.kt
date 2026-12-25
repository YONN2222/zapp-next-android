package com.yonn2222.zapp.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.center
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.LinearGradientShader
import androidx.compose.ui.graphics.Shader
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.yonn2222.zapp.ui.theme.KinoColors
import com.yonn2222.zapp.ui.theme.KinoShapes
import com.yonn2222.zapp.ui.theme.LocalAppearance
import com.yonn2222.zapp.ui.theme.tint

private val COVER_EDGE = 1.25.dp
private val GLASS_EDGE = 1.dp

private val edgeColors = listOf(
	0f to Color.White.copy(alpha = 0.65f),
	0.32f to Color.White.copy(alpha = 0.12f),
	0.62f to Color.White.copy(alpha = 0.05f),
	1f to Color.White.copy(alpha = 0.35f)
)

private val sheenColors = listOf(
	0f to Color.White.copy(alpha = 0.18f),
	0.34f to Color.Transparent
)

private val clearGlass = Brush.verticalGradient(
	listOf(Color.White.copy(alpha = 0.17f), Color.White.copy(alpha = 0.1f))
)

/** Image like an app icon on glass: rounded, with a light edge and a soft sheen from the top left. */
fun Modifier.cover(shape: Shape = KinoShapes.Cover): Modifier = this
	.clip(shape)
	.drawWithCache {
		val sheen = DiagonalGradient(sheenColors)
		onDrawWithContent {
			drawContent()
			drawRect(sheen)
		}
	}
	.border(COVER_EDGE, DiagonalGradient(edgeColors), shape)

/** Light edge of everything that is made of glass. */
fun Modifier.glassEdge(shape: Shape, width: Dp = GLASS_EDGE): Modifier =
	border(width, DiagonalGradient(edgeColors), shape)

/** Translucent glass without blur, for buttons and for everything above a video. */
@Composable
fun Modifier.clearGlass(shape: Shape): Modifier = this
	.background(LocalAppearance.current.glassLook.tint(KinoColors.ClearGlassTint), shape)
	.background(clearGlass, shape)
	.glassEdge(shape)

/** From the top left to the bottom right, the same direction as 145 degrees in CSS. */
private class DiagonalGradient(private val colorStops: List<Pair<Float, Color>>) : ShaderBrush() {

	override fun createShader(size: Size): Shader {
		val length = size.width * DIRECTION.x + size.height * DIRECTION.y
		val centerToEnd = DIRECTION * (length / 2)

		return LinearGradientShader(
			from = size.center - centerToEnd,
			to = size.center + centerToEnd,
			colors = colorStops.map { it.second },
			colorStops = colorStops.map { it.first }
		)
	}

	private companion object {
		val DIRECTION = Offset(0.574f, 0.819f)
	}
}

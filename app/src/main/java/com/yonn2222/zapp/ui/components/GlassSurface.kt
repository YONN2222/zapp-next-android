package com.yonn2222.zapp.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.yonn2222.zapp.data.settings.GlassLook
import com.yonn2222.zapp.ui.theme.KinoColors
import com.yonn2222.zapp.ui.theme.KinoShapes
import com.yonn2222.zapp.ui.theme.KinoTheme
import com.yonn2222.zapp.ui.theme.LocalAppearance
import com.yonn2222.zapp.ui.theme.tint
import dev.chrisbanes.haze.HazeInput
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.blur.HazeBlurStyle
import dev.chrisbanes.haze.blur.HazeColorEffect
import dev.chrisbanes.haze.blur.hazeBlur
import dev.chrisbanes.haze.rememberHazeState

private val strongerColors = ColorMatrix().apply { setToSaturation(1.8f) }

/** Haze draws the fallback on its own where the system can not blur, that is below Android 12. */
private fun glassStyle(look: GlassLook) = HazeBlurStyle {
	blurRadius(40.dp)
	noiseFactor(0.04f)
	backgroundColor(KinoColors.Background)
	colorEffects(
		listOf(
			HazeColorEffect.colorFilter(ColorFilter.colorMatrix(strongerColors)),
			HazeColorEffect.tint(look.tint(KinoColors.GlassTint)),
			HazeColorEffect.tint(KinoColors.GlassMilk)
		)
	)
	fallbackColorEffect(HazeColorEffect.tint(KinoColors.GlassFallback))
}

/**
 * Frosted glass above other content.
 *
 * @param behind state the content behind the glass is registered in with `Modifier.hazeSource`
 */
@Composable
fun GlassSurface(
	behind: HazeState,
	shape: Shape,
	modifier: Modifier = Modifier,
	content: @Composable BoxScope.() -> Unit
) {
	val look = LocalAppearance.current.glassLook
	val style = remember(look) { glassStyle(look) }

	Box(
		modifier = modifier
			.clip(shape)
			.then(
				if (look == GlassLook.Solid) {
					Modifier.background(KinoColors.GlassFallback)
				} else {
					Modifier.hazeBlur(input = HazeInput.Sources(behind), style = style)
				}
			)
			// a bar over the full width has no visible edges
			.then(if (shape == RectangleShape) Modifier else Modifier.glassEdge(shape)),
		content = content
	)
}

@Preview
@Composable
private fun GlassSurfacePreview() {
	KinoTheme {
		GlassSurface(behind = rememberHazeState(), shape = KinoShapes.Capsule) {
			Text("Glas", Modifier.padding(24.dp))
		}
	}
}

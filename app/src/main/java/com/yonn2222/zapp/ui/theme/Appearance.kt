package com.yonn2222.zapp.ui.theme

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import com.yonn2222.zapp.data.settings.AppSettings
import com.yonn2222.zapp.data.settings.CardSize
import com.yonn2222.zapp.data.settings.GlassLook
import org.koin.compose.koinInject

/** What the user can change about the look, only read by the theme and by shared components. */
@Immutable
data class Appearance(
	val cardSize: CardSize = CardSize.Normal,
	val showsCardTitles: Boolean = true,
	val glassLook: GlassLook = GlassLook.Normal
)

val LocalAppearance = staticCompositionLocalOf { Appearance() }

@Composable
fun rememberAppearance(settings: AppSettings = koinInject()): Appearance {
	val cardSize by settings.cardSize.value.collectAsState()
	val showsCardTitles by settings.showsCardTitles.value.collectAsState()
	val glassLook by settings.glassLook.value.collectAsState()

	return Appearance(cardSize, showsCardTitles, glassLook)
}

/** @param normal dark layer that keeps texts on the glass readable */
fun GlassLook.tint(normal: Color): Color = when (this) {
	GlassLook.Clear -> normal.copy(alpha = normal.alpha * 0.7f)
	GlassLook.Normal -> normal
	GlassLook.Solid -> KinoColors.GlassFallback
}

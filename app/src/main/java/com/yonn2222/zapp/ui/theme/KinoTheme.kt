package com.yonn2222.zapp.ui.theme

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier

/** Colours for Material components like dialogs and switches, everything else uses [KinoColors]. */
private val materialColors = darkColorScheme(
	primary = KinoColors.Text,
	onPrimary = KinoColors.Background,
	background = KinoColors.Background,
	onBackground = KinoColors.Text,
	surface = KinoColors.Background,
	onSurface = KinoColors.Text,
	onSurfaceVariant = KinoColors.TextSecondary
)

/** Always dark, independent of the system theme. */
@Composable
fun KinoTheme(appearance: Appearance = Appearance(), content: @Composable () -> Unit) {
	MaterialTheme(colorScheme = materialColors) {
		CompositionLocalProvider(
			LocalContentColor provides KinoColors.Text,
			LocalTextStyle provides KinoType.Body,
			LocalAppearance provides appearance
		) {
			Box(Modifier.background(KinoColors.Background)) {
				content()
			}
		}
	}
}

package com.yonn2222.zapp.ui.theme

import androidx.compose.ui.graphics.Color

object KinoColors {
	val Background = Color.Black
	val Text = Color.White
	val TextSecondary = Color.White.copy(alpha = 0.7f)
	val NavigationInactive = Color.White.copy(alpha = 0.78f)

	/** The only bright colour: live dot, delete actions and errors. */
	val Signal = Color(0xFFFF453A)

	/** Symbols of the rail on televisions, except for the open page. */
	val RailInactive = Color.White.copy(alpha = 0.62f)

	val Surface = Color.White.copy(alpha = 0.11f)
	val SelectedTab = Color.White.copy(alpha = 0.14f)
	val SelectedChoice = Color.White.copy(alpha = 0.18f)
	val InactiveDot = Color.White.copy(alpha = 0.35f)

	/** Dark, so the white progress stands out on bright images. */
	val ProgressTrack = Color.Black.copy(alpha = 0.5f)

	/** Lies on the shade of the player, so it can be light. */
	val PlayerTrack = Color.White.copy(alpha = 0.32f)

	/** Keeps white texts readable on bright content, the milky layer above it makes the glass look frosted. */
	val GlassTint = Color.Black.copy(alpha = 0.45f)
	val GlassMilk = Color.White.copy(alpha = 0.1f)
	val GlassFallback = Color(0xFF1C1C1E).copy(alpha = 0.94f)
	val ClearGlassTint = Color.Black.copy(alpha = 0.38f)

	/** Darker than [GlassTint], because a panel has long texts. */
	val PanelTint = Color.Black.copy(alpha = 0.6f)
}

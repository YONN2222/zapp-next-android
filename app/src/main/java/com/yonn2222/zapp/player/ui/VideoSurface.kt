package com.yonn2222.zapp.player.ui

import android.view.View
import android.view.ViewGroup
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.hideFromAccessibility
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.Player
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView

/** Timeline at the bottom, two lines still fit between it and the buttons in the middle. */
private val CONTROLS_HEIGHT = 88.dp

/**
 * Picture and subtitles without any controls.
 *
 * @param isZoomed fills the screen and cuts off the edges of the picture
 * @param areControlsVisible the subtitles make room for them
 */
@Composable
fun VideoSurface(player: Player, isZoomed: Boolean, areControlsVisible: Boolean) {
	val density = LocalDensity.current
	val controlsHeight = with(density) { CONTROLS_HEIGHT.roundToPx() } + systemBarsSpace().getBottom(density)
	val coveredHeight by rememberUpdatedState(if (areControlsVisible) controlsHeight else 0)

	AndroidView(
		factory = { context ->
			PlayerView(context).apply {
				useController = false
				// the page around it gets the keys and touches
				isFocusable = false
				descendantFocusability = ViewGroup.FOCUS_BLOCK_DESCENDANTS
				subtitleView?.setUserDefaultStyle()
				subtitleView?.setUserDefaultTextSize()
				// the picture has another place after the device was turned
				addOnLayoutChangeListener { _, _, _, _, _, _, _, _, _ -> moveSubtitles(coveredHeight) }
			}
		},
		modifier = Modifier
			.fillMaxSize()
			.semantics { hideFromAccessibility() },
		onRelease = { it.player = null },
		update = { view ->
			view.player = player
			view.resizeMode = if (isZoomed) {
				AspectRatioFrameLayout.RESIZE_MODE_ZOOM
			} else {
				AspectRatioFrameLayout.RESIZE_MODE_FIT
			}
			view.moveSubtitles(coveredHeight)
		}
	)
}

/** Many subtitles bring their own place, so a larger distance to the bottom would not move them. */
private fun PlayerView.moveSubtitles(coveredHeight: Int) {
	val subtitles = subtitleView ?: return

	// in portrait the picture ends far above the controls
	val picture = subtitles.parent as View
	subtitles.translationY = -(picture.bottom - (height - coveredHeight)).coerceIn(0, coveredHeight).toFloat()
}

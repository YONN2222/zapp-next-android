package com.yonn2222.zapp.ui.components.panel

import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.view.Gravity
import android.view.ViewGroup
import android.view.Window
import androidx.activity.ComponentDialog
import androidx.activity.compose.LocalActivity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCompositionContext
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.yonn2222.zapp.R
import com.yonn2222.zapp.data.settings.GlassLook
import com.yonn2222.zapp.ui.theme.KinoColors
import com.yonn2222.zapp.ui.theme.LocalAppearance
import com.yonn2222.zapp.ui.theme.tint

private val CORNER = 28.dp
private val BLUR_RADIUS = 40.dp

/**
 * Window with only the size of the panel. The dialog of Compose is not translucent, so the system
 * would not blur what is behind it.
 */
@Composable
internal fun PanelWindow(
	isAtTheSide: Boolean,
	width: Dp,
	margin: Dp,
	onDismiss: () -> Unit,
	content: @Composable () -> Unit
) {
	val activity = LocalActivity.current!!
	val density = LocalDensity.current
	val glassLook = LocalAppearance.current.glassLook
	val parentComposition = rememberCompositionContext()
	val currentContent by rememberUpdatedState(content)
	val currentOnDismiss by rememberUpdatedState(onDismiss)

	val dialog = remember(isAtTheSide, width) {
		val style = if (isAtTheSide) R.style.PanelAtTheSide else R.style.PanelAtTheBottom

		ComponentDialog(activity, style).apply {
			setContentView(
				ComposeView(activity).apply {
					setParentCompositionContext(parentComposition)
					setContent { currentContent() }
				}
			)
			setCanceledOnTouchOutside(true)
			setOnCancelListener { currentOnDismiss() }

			with(density) {
				window!!.place(isAtTheSide, width.roundToPx(), margin.roundToPx())
				window!!.setGlassBackground(glassLook, CORNER.toPx(), BLUR_RADIUS.roundToPx())
			}
			window!!.hideSystemBarsLike(activity.window)
		}
	}

	DisposableEffect(dialog) {
		dialog.show()
		onDispose { dialog.dismiss() }
	}
}

private fun Window.place(isAtTheSide: Boolean, width: Int, margin: Int) {
	setLayout(width, ViewGroup.LayoutParams.WRAP_CONTENT)
	setGravity(if (isAtTheSide) Gravity.END or Gravity.CENTER_VERTICAL else Gravity.BOTTOM)
	attributes = attributes.apply {
		if (isAtTheSide) x = margin else y = margin
		// keeps clear of the bars of the system while they are hidden in the player
		if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) isFitInsetsIgnoringVisibility = true
	}
}

/** The blur of the system also works above videos. Without it the panel is nearly opaque. */
private fun Window.setGlassBackground(look: GlassLook, cornerPixels: Float, blurPixels: Int) {
	val canBlur = look != GlassLook.Solid && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
		windowManager.isCrossWindowBlurEnabled
	val color = if (canBlur) {
		KinoColors.GlassMilk.compositeOver(look.tint(KinoColors.PanelTint))
	} else {
		KinoColors.GlassFallback
	}

	setBackgroundDrawable(
		GradientDrawable().apply {
			cornerRadius = cornerPixels
			setColor(color.toArgb())
		}
	)

	if (canBlur) {
		setBackgroundBlurRadius(blurPixels)
	}
}

/** A new window would bring the bars back in the player. Before Android 11 it still does as long as it is open. */
private fun Window.hideSystemBarsLike(other: Window) {
	val insets = ViewCompat.getRootWindowInsets(other.decorView) ?: return

	if (!insets.isVisible(WindowInsetsCompat.Type.statusBars())) {
		WindowCompat.getInsetsController(this, decorView).apply {
			systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
			hide(WindowInsetsCompat.Type.systemBars())
		}
	}
}

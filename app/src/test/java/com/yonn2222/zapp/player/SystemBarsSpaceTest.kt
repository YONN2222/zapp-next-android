package com.yonn2222.zapp.player

import android.app.Application
import android.graphics.Insets
import android.graphics.Rect
import android.os.Build
import android.view.ViewGroup
import android.view.WindowInsets
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect as ComposeRect
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.unit.dp
import com.yonn2222.zapp.player.ui.clearOfSystemBars
import com.yonn2222.zapp.ui.theme.KinoSpacing
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowLooper
import org.robolectric.util.ReflectionHelpers
import org.robolectric.util.ReflectionHelpers.ClassParameter

/** Nothing lies below the buttons of the system when they come in, and nothing moves then. */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [Build.VERSION_CODES.M, Build.VERSION_CODES.UPSIDE_DOWN_CAKE])
class SystemBarsSpaceTest {

	private val isOld = Build.VERSION.SDK_INT < Build.VERSION_CODES.R

	/** Landscape with the three buttons at the right side. Old versions only know the upper bar in a real window. */
	private val bars = Rect(0, if (isOld) 0 else 24, 48, 0)

	@Test
	fun controlsKeepClearOfHiddenBars() {
		var controls = ComposeRect.Zero
		val activity = Robolectric.buildActivity(ComponentActivity::class.java).setup().get()
		activity.setContent {
			Box(
				Modifier
					.fillMaxSize()
					.clearOfSystemBars()
			) {
				Box(
					Modifier
						.fillMaxSize()
						.onGloballyPositioned { controls = it.boundsInRoot() }
				)
			}
		}

		ShadowLooper.idleMainLooper()
		val view = activity.findViewById<ViewGroup>(android.R.id.content).getChildAt(0)
		listOf(false, true).forEach { areVisible ->
			view.dispatchApplyWindowInsets(insets(areVisible))
			ShadowLooper.idleMainLooper()
			assertEquals(ComposeRect(0f, bars.top.toFloat(), view.width - 48f, view.height.toFloat()), controls)
		}
	}

	@Test
	fun pagesKeepClearOfABarAtTheSide() {
		var margin = 0.dp
		val activity = Robolectric.buildActivity(ComponentActivity::class.java).setup().get()
		activity.setContent { margin = KinoSpacing.PageMargin }
		ShadowLooper.idleMainLooper()
		val marginWithoutBars = margin

		activity.findViewById<ViewGroup>(android.R.id.content).getChildAt(0).dispatchApplyWindowInsets(insets(areVisible = true))
		ShadowLooper.idleMainLooper()

		assertEquals(marginWithoutBars + 48.dp, margin)
	}

	private fun insets(areVisible: Boolean): WindowInsets {
		if (isOld) {
			return ReflectionHelpers.callConstructor(
				WindowInsets::class.java,
				ClassParameter.from(Rect::class.java, if (areVisible) bars else Rect()),
				ClassParameter.from(Rect::class.java, null),
				ClassParameter.from(Rect::class.java, bars),
				ClassParameter.from(Boolean::class.javaPrimitiveType, false)
			)
		}
		val type = WindowInsets.Type.systemBars()
		return WindowInsets.Builder()
			.setInsetsIgnoringVisibility(type, Insets.of(bars))
			.setInsets(type, if (areVisible) Insets.of(bars) else Insets.NONE)
			.setVisible(type, areVisible)
			.build()
	}
}

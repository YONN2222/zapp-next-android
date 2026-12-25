package com.yonn2222.zapp.player

import android.app.Application
import android.os.SystemClock
import android.view.MotionEvent
import android.view.ViewGroup
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import com.yonn2222.zapp.player.ui.Level
import com.yonn2222.zapp.player.ui.levelSwipes
import com.yonn2222.zapp.player.ui.playerTouches
import java.util.concurrent.TimeUnit
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowLooper

@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class)
class PlayerGesturesTest {

	private lateinit var video: ViewGroup
	private var taps = 0
	private val levels = mutableSetOf<Level>()

	@Before
	fun showVideo() {
		val activity = Robolectric.buildActivity(ComponentActivity::class.java).setup().get()
		activity.setContent {
			Spacer(
				Modifier
					.fillMaxSize()
					.playerTouches(onTap = { taps++ }, onDoubleTap = {}, onZoom = {})
					.levelSwipes(isEnabled = true) { level, _ -> levels += level }
			)
		}
		ShadowLooper.idleMainLooper()
		video = activity.findViewById<ViewGroup>(android.R.id.content).getChildAt(0) as ViewGroup
	}

	@Test
	fun tapIsATap() {
		swipe(100f, 100f, 100f, 100f)

		assertEquals(1, taps)
	}

	@Test
	fun swipeForTheSystemBarsIsNoTap() {
		val x = video.width / 2f
		val y = video.height / 2f

		swipe(x, video.height - 1f, x, y)
		swipe(video.width - 1f, y, x, y)

		assertEquals(0, taps)
	}

	@Test
	fun swipeAtTheSideChangesTheVolume() {
		val x = video.width - 10f

		swipe(x, video.height / 2f, x, video.height / 4f)

		assertEquals(setOf(Level.Volume), levels)
		assertEquals(0, taps)
	}

	private fun swipe(startX: Float, startY: Float, endX: Float, endY: Float) {
		val start = SystemClock.uptimeMillis()

		(0..10).forEach { step ->
			val action = when (step) {
				0 -> MotionEvent.ACTION_DOWN
				10 -> MotionEvent.ACTION_UP
				else -> MotionEvent.ACTION_MOVE
			}
			val x = startX + (endX - startX) * step / 10
			val y = startY + (endY - startY) * step / 10
			val event = MotionEvent.obtain(start, SystemClock.uptimeMillis(), action, x, y, 0)
			video.dispatchTouchEvent(event)
			ShadowLooper.idleMainLooper(16, TimeUnit.MILLISECONDS)
		}
		// a tap counts when no second one follows, and only the real clock ends that time
		repeat(10) {
			Thread.sleep(50)
			ShadowLooper.idleMainLooper()
		}
	}
}

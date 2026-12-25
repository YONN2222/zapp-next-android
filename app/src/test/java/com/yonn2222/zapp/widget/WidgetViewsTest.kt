package com.yonn2222.zapp.widget

import android.app.Application
import android.content.Context
import android.graphics.Bitmap
import android.view.View
import android.widget.FrameLayout
import android.widget.RemoteViews
import android.widget.TextView
import androidx.test.core.app.ApplicationProvider
import com.yonn2222.zapp.R
import org.joda.time.DateTime
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/** Inflates the widgets like a home screen does, on the oldest and a new Android. */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [23, 34])
class WidgetViewsTest {

	private val context: Context = ApplicationProvider.getApplicationContext()

	@Test
	fun aWideWidgetShowsTwoVideosAndASmallOneOnlyTheFirst() {
		val cover = Bitmap.createBitmap(48, 27, Bitmap.Config.ARGB_8888)
		val tiles = listOf(tile("first", cover), tile("second", null))

		assertEquals(listOf("first", "second"), titles(startedViews(context, tiles, isWide = true)))
		assertEquals(listOf("first"), titles(startedViews(context, tiles, isWide = false)))
	}

	@Test
	fun aTapOnAVideoLeadsToItsLink() {
		val root = inflate(startedViews(context, listOf(tile("first", null)), isWide = false))

		root.findViewById<View>(R.id.widget_tile).performClick()

		val intent = shadowOf(context as Application).nextStartedActivity
		assertEquals(WidgetLink.Started("first"), parseWidgetLink(intent.data))
	}

	@Test
	fun theLiveWidgetShowsAllChannelsOnlyWhenWide() {
		val end = DateTime.now().plusHours(1)
		val lines = listOf(ChannelLine("zdf", "ZDF", "Film", end), ChannelLine("arte", "ARTE", null, null))

		assertEquals(listOf("Film", ""), titles(liveViews(context, lines, isWide = true)))
		assertEquals(listOf("Film"), titles(liveViews(context, lines, isWide = false)))
		assertEquals(View.VISIBLE, inflate(liveViews(context, emptyList(), true)).findViewById<View>(R.id.widget_empty).visibility)
	}

	private fun tile(id: String, cover: Bitmap?) = TileWithCover(StartedTile(id, id, 12, 0.5f, null), cover)

	private fun inflate(views: RemoteViews): View = views.apply(context, FrameLayout(context))

	/** Of all videos or channels. */
	private fun titles(views: RemoteViews): List<String> {
		val root = inflate(views)
		val container = root.findViewById<android.view.ViewGroup>(R.id.widget_tiles)
			?: root.findViewById(R.id.widget_rows)

		return (0 until container.childCount).map {
			container.getChildAt(it).findViewById<TextView>(R.id.widget_title).text.toString()
		}
	}
}

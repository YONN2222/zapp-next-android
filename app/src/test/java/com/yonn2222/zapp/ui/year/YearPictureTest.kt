package com.yonn2222.zapp.ui.year

import android.app.Application
import android.content.Context
import android.graphics.Color
import androidx.test.core.app.ApplicationProvider
import com.yonn2222.zapp.data.history.HistoryEntry
import com.yonn2222.zapp.data.history.yearInReview
import org.joda.time.DateTime
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class YearPictureTest {

	private val context = ApplicationProvider.getApplicationContext<Context>()

	@Test
	fun pictureOfAYearCanBeDrawn() {
		val start = DateTime.parse("2026-05-01T12:00:00Z")
		val entry = HistoryEntry(
			id = "a", showId = "a", title = "Title", channel = "ARD", start = start, end = start, playedSeconds = 20_000.0
		)

		val picture = yearPicture(context, yearInReview(2026, listOf(entry))!!, showsTitles = true)

		assertEquals(listOf(1080, 1920), listOf(picture.width, picture.height))
		assertEquals(Color.BLACK, picture.getPixel(0, 0))
	}
}

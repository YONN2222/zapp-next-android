package com.yonn2222.zapp.widget

import android.app.Application
import androidx.core.net.toUri
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class)
class WidgetLinksTest {

	@Test
	fun aLinkIsReadAsItWasWritten() {
		val started = WidgetLink.Started("zdf:a b&id=other/?#")

		assertEquals(started, parseWidgetLink(started.uri))
		assertEquals("zapp://channel?id=das_erste", WidgetLink.Channel("das_erste").uri.toString())
		assertEquals(WidgetLink.Channel("das_erste"), parseWidgetLink("zapp://channel?id=das_erste".toUri()))
	}

	@Test
	fun brokenAndForeignLinksOpenNothing() {
		val links = listOf(
			"zapp:channel", "zapp:started?id=1", "zapp://channel", "zapp://channel?id=", "zapp://settings?id=1",
			"https://channel?id=zdf", "file:///data/zapp", ""
		)

		links.forEach { assertNull(it, parseWidgetLink(it.toUri())) }
		assertNull(parseWidgetLink(null))
	}
}

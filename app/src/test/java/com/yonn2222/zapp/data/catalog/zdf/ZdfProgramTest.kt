package com.yonn2222.zapp.data.catalog.zdf

import android.app.Application
import org.joda.time.DateTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class)
class ZdfProgramTest {

	@Test
	fun showsNeedTitleAndTimesButNoVideo() {
		val json = """{"data":{"epg":[{"broadcasts":[
			{"title":"Der Grüffelo","text":"Eine Maus.<br/><br/>Und ein Grüffelo.",
				"airtimeBegin":"2026-12-24T06:55:00+01:00","airtimeEnd":"2026-12-24T07:20:00+01:00",
				"video":{"teaser":{"imageWithoutLogo":{"layouts":{"dim768X432":"https://www.zdf.de/a.jpg"}}}}},
			{"title":"heute","text":null,
				"airtimeBegin":"2026-12-24T19:00:00+01:00","airtimeEnd":"2026-12-24T19:20:00+01:00","video":null},
			{"title":"Ohne Ende","airtimeBegin":"2026-12-24T19:20:00+01:00","airtimeEnd":null}
		]}]}}"""

		val shows = parseGraphQlData(json, "epg", Array<ZdfProgram>::class.java).toList().toShows()

		assertEquals(listOf("Der Grüffelo", "heute"), shows.map { it.title })
		assertEquals("Eine Maus.\n\nUnd ein Grüffelo.", shows[0].description)
		assertEquals(DateTime.parse("2026-12-24T06:55:00+01:00").millis, shows[0].start)
		assertEquals("https://www.zdf.de/a.jpg", shows[0].imageUrl)
		assertNull(shows[1].imageUrl)
	}
}

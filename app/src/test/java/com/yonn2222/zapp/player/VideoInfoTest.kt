package com.yonn2222.zapp.player

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class VideoInfoTest {

	@Test
	fun testLowerQualityUrl() {
		val videoInfo = VideoInfo(
			title = "",
			url = "medium",
			urlHighestQuality = "high",
			urlLowestQuality = "low"
		)

		assertEquals("medium", videoInfo.getAlternativeUrl("high"))
		assertEquals("low", videoInfo.getAlternativeUrl("medium"))
		assertNull(videoInfo.getAlternativeUrl("low"))
		assertNull(videoInfo.getAlternativeUrl("unknown"))
		assertNull(VideoInfo(title = "", url = "same", urlHighestQuality = "same").getAlternativeUrl("same"))
	}
}

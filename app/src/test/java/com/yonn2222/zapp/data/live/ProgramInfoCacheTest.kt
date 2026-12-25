package com.yonn2222.zapp.data.live

import com.yonn2222.zapp.data.live.api.model.Channel
import org.joda.time.DateTime
import org.junit.Assert
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.JUnit4

@RunWith(JUnit4::class)
class ProgramInfoCacheTest {

	private lateinit var programInfoCache: ProgramInfoCache

	@Before
	fun setup() {
		programInfoCache = ProgramInfoCache()
	}

	@Test
	fun testOldShowIsNotCached() {
		// prepare
		val oldShow = LiveShow(
			title = "title",
			startTime = DateTime.now().minusHours(2),
			endTime = DateTime.now().minusHours(1)
		)

		// act
		programInfoCache.save(Channel.ARTE, oldShow)
		val cachedShow = programInfoCache.getShow(Channel.ARTE)

		// assert
		Assert.assertNull(cachedShow)
	}
}

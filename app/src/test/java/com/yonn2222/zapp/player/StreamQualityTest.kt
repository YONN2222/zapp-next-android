package com.yonn2222.zapp.player

import android.app.Application
import android.content.Context
import androidx.media3.exoplayer.trackselection.DefaultTrackSelector
import androidx.test.core.app.ApplicationProvider
import com.yonn2222.zapp.data.settings.StreamQualityBucket
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class)
class StreamQualityTest {

	private val trackSelector = DefaultTrackSelector(ApplicationProvider.getApplicationContext<Context>())

	@Test
	fun everyQualityReplacesTheLimitsOfThePreviousOne() {
		trackSelector.setStreamQuality(StreamQualityBucket.MEDIUM)
		assertEquals(360, trackSelector.parameters.maxVideoHeight)

		trackSelector.setStreamQuality(StreamQualityBucket.LOWEST)
		assertEquals(true, trackSelector.parameters.forceLowestBitrate)
		assertEquals(Int.MAX_VALUE, trackSelector.parameters.maxVideoHeight)

		trackSelector.setStreamQuality(StreamQualityBucket.HIGHEST)
		assertEquals(false, trackSelector.parameters.forceLowestBitrate)
	}
}

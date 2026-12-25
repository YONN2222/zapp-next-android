package com.yonn2222.zapp.player

import androidx.media3.exoplayer.trackselection.DefaultTrackSelector
import com.yonn2222.zapp.data.settings.StreamQualityBucket

private const val MEDIUM_QUALITY_MAX_WIDTH = 640
private const val MEDIUM_QUALITY_MAX_HEIGHT = 360

/** For adaptive streams, all others have one address per quality. */
internal fun DefaultTrackSelector.setStreamQuality(quality: StreamQualityBucket) {
	val parameters = buildUponParameters()
		.clearVideoSizeConstraints()
		.setForceLowestBitrate(quality == StreamQualityBucket.LOWEST)

	if (quality == StreamQualityBucket.MEDIUM) {
		parameters.setMaxVideoSize(MEDIUM_QUALITY_MAX_WIDTH, MEDIUM_QUALITY_MAX_HEIGHT)
	}

	setParameters(parameters)
}

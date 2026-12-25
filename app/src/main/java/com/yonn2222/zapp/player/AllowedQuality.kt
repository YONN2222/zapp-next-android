package com.yonn2222.zapp.player

import com.yonn2222.zapp.data.settings.AppSettings
import com.yonn2222.zapp.data.settings.StreamQualityBucket

/** Which quality the user allows in the current network. */
class AllowedQuality(private val settings: AppSettings, private val mobileDataWatcher: MobileDataWatcher) {

	/** Consent for the current video only. */
	var mayUseMobileDataOnce = false

	/** @return null if the user has not allowed to use mobile data */
	fun find(video: VideoInfo, isCasting: Boolean): StreamQualityBucket? {
		val mobileQuality = settings.mobileQuality.value.value.takeIf { it != StreamQualityBucket.DISABLED }

		return when {
			// a television loads the video itself
			isCasting -> settings.wifiQuality.value.value
			video.isOfflineVideo -> StreamQualityBucket.HIGHEST
			!mobileDataWatcher.isOnMobileData -> settings.wifiQuality.value.value
			else -> mobileQuality ?: StreamQualityBucket.MEDIUM.takeIf { mayUseMobileDataOnce }
		}
	}
}

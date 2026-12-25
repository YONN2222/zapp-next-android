package com.yonn2222.zapp.player

import com.yonn2222.zapp.data.settings.StreamQualityBucket

/** Remembers which addresses a device could not play, so another file of the same video is used. */
class PlayableUrls {

	private val unplayable = mutableSetOf<String>()

	/** @return address or path of a download */
	fun find(video: VideoInfo, quality: StreamQualityBucket): String {
		var url = video.getPlaybackUrlOrFilePath(quality)

		while (url in unplayable) {
			url = video.getAlternativeUrl(url) ?: return url
		}

		return url
	}

	/** @return true if there is another file to continue with */
	fun reject(video: VideoInfo, url: String): Boolean {
		if (video.getAlternativeUrl(url) == null) {
			return false
		}

		unplayable.add(url)
		return true
	}
}

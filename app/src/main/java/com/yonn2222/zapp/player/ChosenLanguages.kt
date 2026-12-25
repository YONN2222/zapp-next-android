package com.yonn2222.zapp.player

/**
 * What the viewer has chosen for the last video. Outlives the player, which ends whenever its page
 * is not visible, for example while the screen is off.
 */
class ChosenLanguages {

	private var videoKey: String? = null

	/** [TrackOption.label], null as long as nothing was chosen. */
	var audio: String? = null
	var subtitles: String? = null

	/** Forgets the choice if this is another video. */
	fun startVideo(video: VideoInfo) {
		val key = video.apiId ?: video.channelId ?: video.url
		if (key != videoKey) clear()
		videoKey = key
	}

	fun clear() {
		videoKey = null
		audio = null
		subtitles = null
	}
}

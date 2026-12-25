package com.yonn2222.zapp.player

import androidx.annotation.DrawableRes
import com.yonn2222.zapp.data.catalog.withoutSeries
import com.yonn2222.zapp.data.library.MediathekShow
import com.yonn2222.zapp.data.library.PersistedMediathekShow
import com.yonn2222.zapp.data.library.Quality
import com.yonn2222.zapp.data.live.channels.ChannelModel
import com.yonn2222.zapp.data.settings.StreamQualityBucket
import java.io.Serializable

data class VideoInfo(
	var id: Int = 0,
	var title: String,
	var url: String,
	var urlLowestQuality: String? = null,
	var urlHighestQuality: String? = null,
	var subtitle: String? = null,
	var subtitles: List<VideoSubtitle> = emptyList(),
	var filePath: String? = null,
	var hasDuration: Boolean = false,
	var websiteUrl: String? = null,
	var channel: String? = null,

	/** Video file of the same version, if [url] is an adaptive stream. */
	var fileUrl: String? = null,
	@DrawableRes var artworkVectorDrawableResId: Int = 0,

	/** Only for channels of the live page. */
	val channelId: String? = null,

	/** See [MediathekShow.apiId], null for live streams. */
	val apiId: String? = null
) : Serializable {

	companion object {

		const val LANGUAGE_GERMAN = "deu"

		@JvmStatic
		fun fromShow(persistedShow: PersistedMediathekShow): VideoInfo {
			val show = persistedShow.mediathekShow

			return VideoInfo(
				title = show.title,
				url = show.hlsUrl ?: show.videoUrl,
				apiId = show.apiId
			).apply {
				id = persistedShow.id

				// an adaptive stream already contains all qualities
				if (show.hlsUrl != null) {
					fileUrl = show.videoUrl
				} else {
					urlHighestQuality = show.getVideoUrl(Quality.High)
					urlLowestQuality = show.getVideoUrl(Quality.Low)
				}

				filePath = persistedShow.downloadedFile
				subtitle = show.topic
				subtitles = getSubtitles(show)
				hasDuration = true
				websiteUrl = show.websiteUrl
				channel = show.channel
			}
		}

		@JvmStatic
		fun fromChannel(channel: ChannelModel): VideoInfo {
			return VideoInfo(
				title = channel.name,
				url = channel.streamUrl,
				artworkVectorDrawableResId = channel.drawableId,
				channelId = channel.id
			)
		}

		fun getSubtitles(show: MediathekShow): List<VideoSubtitle> {
			return if (show.hasSubtitle) {
				listOf(VideoSubtitle(show.subtitleUrl!!, LANGUAGE_GERMAN))
			} else {
				emptyList()
			}
		}

	}

	val hasSubtitles: Boolean
		// no subtitle support for downloaded videos yet
		get() = subtitles.isNotEmpty() && !isOfflineVideo

	val isOfflineVideo: Boolean
		get() = filePath != null

	/** Name of the series, the film or the channel. */
	val heading: String
		get() = if (hasDuration && !subtitle.isNullOrBlank()) subtitle!! else title

	/** Name of the episode. Films have the same text for both. */
	val episodeTitle: String?
		get() = (if (hasDuration) title else subtitle).takeIf { it != heading }?.withoutSeries(heading)

	/** @return true if the address belongs to the version that is being played */
	fun isSameVersion(otherUrl: String): Boolean {
		return otherUrl == url || otherUrl == fileUrl
	}

	fun getPlaybackUrlOrFilePath(quality: StreamQualityBucket): String {
		return if (isOfflineVideo) {
			filePath!!
		} else when (quality) {
			StreamQualityBucket.MEDIUM -> url
			StreamQualityBucket.HIGHEST -> urlHighestQuality ?: url
			else -> urlLowestQuality ?: url
		}
	}

	/**
	 * @return url of the next lower quality, at the end the file next to an adaptive stream, or null if there is none
	 */
	fun getAlternativeUrl(currentUrl: String): String? {
		val urls = listOfNotNull(urlHighestQuality, url, urlLowestQuality, fileUrl).distinct()
		val currentIndex = urls.indexOf(currentUrl)

		return if (currentIndex == -1) null else urls.getOrNull(currentIndex + 1)
	}
}

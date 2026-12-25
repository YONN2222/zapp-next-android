package com.yonn2222.zapp.data.library

import android.content.Context
import android.text.format.DateUtils
import androidx.annotation.Keep
import com.google.gson.annotations.SerializedName
import com.yonn2222.zapp.BuildConfig
import com.yonn2222.zapp.util.IntentHelper
import java.io.File
import java.io.Serializable
import org.joda.time.DateTime
import org.joda.time.DateTimeZone

@Keep
data class MediathekShow(
	@SerializedName("id")
	val apiId: String,
	val topic: String = "",
	val title: String,
	val description: String? = null,
	val channel: String,
	val timestamp: Int = 0,
	val size: Long = 0,
	val duration: String? = null,
	val filmlisteTimestamp: Int = 0,

	@SerializedName("url_website")
	val websiteUrl: String? = null,

	@SerializedName("url_subtitle")
	val subtitleUrl: String? = null,

	@SerializedName("url_video")
	val videoUrl: String,

	@SerializedName("url_video_low")
	val videoUrlLow: String? = null,

	@SerializedName("url_video_hd")
	val videoUrlHd: String? = null,

	val imageUrl: String? = null,

	/** Adaptive stream, preferred for playback. The other urls are needed for downloads. */
	@SerializedName("url_hls")
	val hlsUrl: String? = null,

	/** See [com.yonn2222.zapp.data.catalog.CatalogItem.detailsUrl], needed to load new video urls. */
	val detailsUrl: String? = null,

	// only for episodes of the catalog, needed to find the next one
	val seriesId: String? = null,
	val seasonTitle: String? = null,
	val episodeNumber: Int? = null,

	/** Key of a group in [com.yonn2222.zapp.data.catalog.RowGroups], if it is known. */
	val genre: String? = null,

	/** Null if the broadcaster does not say when the video is removed. */
	val availableUntil: DateTime? = null,

	/** Null if the broadcaster does not name one. */
	val minimumAge: Int? = null,
) : Serializable {

	val formattedTimestamp: CharSequence
		get() {
			if (timestamp == 0) {
				return "?"
			}

			val time = DateTimeZone
				.forID("Europe/Berlin")
				.convertLocalToUTC(timestamp * DateUtils.SECOND_IN_MILLIS, false)

			return DateUtils.getRelativeTimeSpanString(time)
		}

	val hasSubtitle
		get() = !subtitleUrl.isNullOrEmpty()

	/** Null if this video can not be downloaded. A file is always preferred. */
	val downloadKind: DownloadKind?
		get() = when {
			!BuildConfig.DOWNLOADS_ENABLED -> null
			Quality.entries.any(::hasDownloadQuality) -> DownloadKind.File
			streamToStore != null -> DownloadKind.Stream
			else -> null
		}

	val supportedDownloadQualities: List<Quality>
		get() = when (downloadKind) {
			DownloadKind.File -> Quality.entries.filter(::hasDownloadQuality)
			DownloadKind.Stream -> Quality.entries
			null -> emptyList()
		}

	/** Address of the adaptive stream for videos without a file. */
	val streamToStore: String?
		get() = listOfNotNull(hlsUrl, videoUrl).find { it.substringBefore('?').endsWith(".m3u8") }

	fun getVideoUrl(quality: Quality): String? {
		return when (quality) {
			Quality.Low -> if (videoUrlLow.isNullOrEmpty()) null else videoUrlLow
			Quality.Medium -> videoUrl
			Quality.High -> if (videoUrlHd.isNullOrEmpty()) null else videoUrlHd
		}
	}

	fun hasAnyDownloadQuality(): Boolean {
		return supportedDownloadQualities.isNotEmpty()
	}

	private fun hasDownloadQuality(quality: Quality): Boolean {
		val videoUrl = getVideoUrl(quality)
		return isValidDownloadUrl(videoUrl)
	}

	fun getDownloadFileName(quality: Quality): String {
		val videoUrl = getVideoUrl(quality)
			?: throw IllegalArgumentException("No download file available for quality $quality.")
		return getDownloadFileName(videoUrl)
	}

	/**
	 * Shares this shows url to other video player or editor apps in the Android system.
	 *
	 * @param quality Quality to share. Default is highest available quality.
	 * Non existing qualities will fall back to existing ones.
	 */
	fun playExternally(context: Context, quality: Quality = Quality.High) {
		val url = getVideoUrl(quality) ?: videoUrl
		IntentHelper.playVideo(context, url, "$topic - $title")
	}

	private fun getDownloadFileName(videoUrl: String): String {
		val extension = File(videoUrl).extension

		// needed for samsung devices
		val maxFileNameLength = 120
		var fileName =
			if (title.length <= maxFileNameLength) title else title.substring(0, maxFileNameLength)

		// replace characters that may crash download manager
		fileName = fileName.replace("[\\\\/:*?\"<>|%]".toRegex(), "-")
		fileName = fileName.replace("\\.\\.\\.".toRegex(), "…")

		return "$fileName.$extension"
	}

	private fun isValidDownloadUrl(url: String?): Boolean {
		if (url.isNullOrEmpty()) {
			return false
		}

		val path = url.substringBefore('?')
		return !path.endsWith("m3u8") && !path.endsWith("csmil")
	}
}

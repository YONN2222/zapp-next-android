package com.yonn2222.zapp.player

import androidx.media3.cast.DefaultMediaItemConverter
import androidx.media3.cast.MediaItemConverter
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.util.Util
import com.google.android.gms.cast.HlsSegmentFormat
import com.google.android.gms.cast.HlsVideoSegmentFormat
import com.google.android.gms.cast.MediaInfo
import com.google.android.gms.cast.MediaQueueItem
import com.google.android.gms.cast.MediaTrack

/** The receiver expects transport streams, only the videos of ARTE consist of mp4 pieces. */
private const val ARTE_HOST = "manifest-arte.akamaized.net"

/** Tells the television what kind of video it gets and where its subtitles are, Media3 leaves out both. */
class CastItemConverter : MediaItemConverter {

	private val converter = DefaultMediaItemConverter()

	override fun toMediaItem(mediaQueueItem: MediaQueueItem): MediaItem = converter.toMediaItem(mediaQueueItem)

	override fun toMediaQueueItem(mediaItem: MediaItem): MediaQueueItem {
		val video = mediaItem.localConfiguration!!
		val isStream = Util.inferContentType(video.uri) == C.CONTENT_TYPE_HLS
		val info = converter.toMediaQueueItem(mediaItem).media!!

		val completeInfo = MediaInfo.Builder(info.contentId)
			.setContentUrl(info.contentUrl!!)
			.setContentType(if (isStream) MimeTypes.APPLICATION_M3U8 else MimeTypes.VIDEO_MP4)
			.setStreamType(info.streamType)
			.setMetadata(info.metadata)
			.setCustomData(info.customData)
			.setMediaTracks(video.subtitleConfigurations.mapIndexed(::toTrack))

		if (video.uri.host == ARTE_HOST) {
			completeInfo.setHlsSegmentFormat(HlsSegmentFormat.FMP4)
			completeInfo.setHlsVideoSegmentFormat(HlsVideoSegmentFormat.FMP4)
		}

		return MediaQueueItem.Builder(completeInfo.build()).build()
	}

	private fun toTrack(index: Int, subtitle: MediaItem.SubtitleConfiguration): MediaTrack {
		return MediaTrack.Builder(index + 1L, MediaTrack.TYPE_TEXT)
			.setSubtype(MediaTrack.SUBTYPE_SUBTITLES)
			.setContentId(subtitle.uri.toString())
			.setContentType(subtitle.mimeType)
			.setLanguage(subtitle.language)
			.setName(subtitle.label)
			.build()
	}
}

package com.yonn2222.zapp.player

import android.content.Context
import android.graphics.Bitmap
import androidx.appcompat.content.res.AppCompatResources
import androidx.core.graphics.drawable.toBitmap
import androidx.core.net.toUri
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.MimeTypes
import com.yonn2222.zapp.download.StoredStream
import java.io.ByteArrayOutputStream

/** @param url address of the quality to play or path of a download */
fun VideoInfo.toMediaItem(context: Context, url: String): MediaItem {
	val metadata = MediaMetadata.Builder()
		.setTitle(title)
		.setArtist(subtitle)

	if (artworkVectorDrawableResId != 0) {
		metadata.setArtworkData(loadLogo(context), MediaMetadata.PICTURE_TYPE_FRONT_COVER)
	}

	val storedStream = StoredStream.fromPath(url)?.takeIf { isOfflineVideo }
	val item = storedStream?.toMediaItem()?.buildUpon() ?: MediaItem.Builder().setUri(url)

	return item
		.setMediaMetadata(metadata.build())
		.setSubtitleConfigurations(if (hasSubtitles) subtitles.map { it.toConfiguration() } else emptyList())
		.build()
}

private fun VideoSubtitle.toConfiguration(): MediaItem.SubtitleConfiguration {
	val mimeType = if (url.endsWith("vtt", ignoreCase = true)) MimeTypes.TEXT_VTT else MimeTypes.APPLICATION_TTML

	return MediaItem.SubtitleConfiguration.Builder(url.toUri())
		.setMimeType(mimeType)
		.setLanguage(language)
		.setLabel(label)
		.setSelectionFlags(C.SELECTION_FLAG_AUTOSELECT)
		.build()
}

private fun VideoInfo.loadLogo(context: Context): ByteArray? {
	val logo = AppCompatResources.getDrawable(context, artworkVectorDrawableResId)?.toBitmap() ?: return null

	return ByteArrayOutputStream().use { stream ->
		logo.compress(Bitmap.CompressFormat.PNG, 0, stream)
		stream.toByteArray()
	}
}

package com.yonn2222.zapp.download

import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.StreamKey

/**
 * Adaptive stream of which only some parts are stored.
 *
 * @param keys the stored video quality, audio language and subtitles, empty if the stream has only one
 */
data class StoredStream(val address: String, val keys: List<StreamKey>) {

	/** Tells everything needed to play it again, stored in the library in place of the path of a file. */
	val path: String
		get() = "$address#${keys.joinToString(",")}"

	fun toMediaItem(): MediaItem = MediaItem.Builder()
		.setUri(address)
		.setMimeType(MimeTypes.APPLICATION_M3U8)
		.setStreamKeys(keys)
		.build()

	companion object {

		/** @return null if it is the path of a file or an address that was not made by [path] */
		fun fromPath(path: String): StoredStream? {
			if (!path.startsWith("http") || '#' !in path) {
				return null
			}

			val keys = path.substringAfterLast('#').split(',').filter { it.isNotEmpty() }.map { key ->
				val (period, group, stream) = key.split('.').map { it.toInt() }
				StreamKey(period, group, stream)
			}
			return StoredStream(path.substringBeforeLast('#'), keys)
		}
	}
}

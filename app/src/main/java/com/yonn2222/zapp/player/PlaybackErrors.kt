package com.yonn2222.zapp.player

import androidx.annotation.StringRes
import androidx.media3.common.PlaybackException
import androidx.media3.datasource.HttpDataSource.InvalidResponseCodeException
import com.yonn2222.zapp.R
import com.yonn2222.zapp.data.catalog.Broadcaster
import com.yonn2222.zapp.data.network.TOO_MANY_REQUESTS
import com.yonn2222.zapp.data.network.TooManyRequestsException

/**
 * Tells the user why the video can not be played.
 *
 * @param name for the place in the [text], if it has one
 * @param isConnectionLost true if the video can go on as soon as there is a connection again
 */
data class PlayerError(@StringRes val text: Int, val name: String = "", val isConnectionLost: Boolean = false)

/** The codes of one kind of error follow each other. */
val PlaybackException.isDecodingError: Boolean
	get() = errorCode in PlaybackException.ERROR_CODE_DECODER_INIT_FAILED until
		PlaybackException.ERROR_CODE_AUDIO_TRACK_INIT_FAILED

fun playerError(error: PlaybackException, video: VideoInfo): PlayerError {
	val isRefused = generateSequence(error.cause) { it.cause }.any {
		it is TooManyRequestsException || it is InvalidResponseCodeException && it.responseCode == TOO_MANY_REQUESTS
	}

	if (isRefused) return PlayerError(R.string.broadcaster_rests, broadcasterName(video))

	val isConnectionLost = error.errorCode == PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_FAILED ||
		error.errorCode == PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_TIMEOUT
	return PlayerError(errorText(error), isConnectionLost = isConnectionLost)
}

private fun broadcasterName(video: VideoInfo): String {
	val broadcaster = Broadcaster.entries.find { it.key == video.apiId?.substringBefore(':') }

	return broadcaster?.displayName ?: video.channel ?: video.title
}

@StringRes
private fun errorText(error: PlaybackException): Int = when (error.errorCode) {
	PlaybackException.ERROR_CODE_IO_NO_PERMISSION,
	PlaybackException.ERROR_CODE_IO_FILE_NOT_FOUND -> R.string.error_stream_no_file_access

	PlaybackException.ERROR_CODE_IO_BAD_HTTP_STATUS -> R.string.error_stream_no_bad_http_status

	in PlaybackException.ERROR_CODE_IO_UNSPECIFIED until
		PlaybackException.ERROR_CODE_PARSING_CONTAINER_MALFORMED -> R.string.error_stream_io

	in PlaybackException.ERROR_CODE_PARSING_CONTAINER_MALFORMED until
		PlaybackException.ERROR_CODE_DRM_UNSPECIFIED -> R.string.error_stream_unsupported

	else -> R.string.error_stream_unknown
}

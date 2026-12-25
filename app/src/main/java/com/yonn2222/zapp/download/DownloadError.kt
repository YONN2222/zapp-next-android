package com.yonn2222.zapp.download

import androidx.annotation.StringRes
import com.yonn2222.zapp.R
import java.net.HttpURLConnection
import kotlin.time.Duration
import kotlin.time.Duration.Companion.hours

/** Why a download has failed for good. */
enum class DownloadError(@StringRes val text: Int) {
	Blocked(R.string.download_error_blocked),
	Gone(R.string.download_error_gone),
	Storage(R.string.download_error_storage),
	Connection(R.string.download_error_connection);

	companion object {
		fun ofHttpStatus(code: Int): DownloadError = when (code) {
			HttpURLConnection.HTTP_NOT_FOUND, HttpURLConnection.HTTP_GONE -> Gone
			HttpURLConnection.HTTP_UNAUTHORIZED, HttpURLConnection.HTTP_FORBIDDEN, 451 -> Blocked
			else -> Connection
		}
	}
}

/** @param retryAfter how long the server wants to be left alone, null if it does not say */
class DownloadFailedException(
	val error: DownloadError,
	cause: Throwable? = null,
	val retryAfter: Duration? = null
) : Exception("Download failed: $error", cause)

/** @return what the server wants before the next try, but never more than an hour */
fun minimumWait(retryAfter: Duration?): Duration = retryAfter?.coerceAtMost(1.hours) ?: Duration.ZERO

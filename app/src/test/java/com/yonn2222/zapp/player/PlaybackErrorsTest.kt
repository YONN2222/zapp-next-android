package com.yonn2222.zapp.player

import android.app.Application
import androidx.media3.common.PlaybackException
import androidx.media3.datasource.DataSpec
import androidx.media3.datasource.HttpDataSource.HttpDataSourceException
import androidx.media3.datasource.HttpDataSource.InvalidResponseCodeException
import com.yonn2222.zapp.R
import com.yonn2222.zapp.data.network.TooManyRequestsException
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class)
class PlaybackErrorsTest {

	private val request = DataSpec.Builder().setUri("https://example.com/video.mp4").build()
	private val zdfVideo = VideoInfo(title = "Film", url = "", apiId = "zdf:film", channel = "ZDFneo")

	@Test
	fun aRestingServerIsNamed() {
		val resting = HttpDataSourceException(TooManyRequestsException(), request, 0, HttpDataSourceException.TYPE_OPEN)

		assertEquals(PlayerError(R.string.broadcaster_rests, "ZDF"), playerError(ioError(status(429)), zdfVideo))
		assertEquals(PlayerError(R.string.broadcaster_rests, "ZDF"), playerError(ioError(resting), zdfVideo))
		// a video of the classic list and a live channel have no broadcaster of the catalog
		assertEquals("NDR", playerError(ioError(status(429)), VideoInfo(title = "Film", url = "", channel = "NDR", apiId = "abc")).name)
		assertEquals("Das Erste", playerError(ioError(status(429)), VideoInfo(title = "Das Erste", url = "")).name)

		assertEquals(PlayerError(R.string.error_stream_no_bad_http_status), playerError(ioError(status(404)), zdfVideo))
	}

	private fun status(code: Int) = InvalidResponseCodeException(code, null, null, emptyMap(), request, ByteArray(0))

	private fun ioError(cause: Exception) = PlaybackException(null, cause, PlaybackException.ERROR_CODE_IO_BAD_HTTP_STATUS)
}

package com.yonn2222.zapp.download

import android.app.Application
import android.content.Context
import androidx.media3.datasource.cache.Cache
import androidx.test.core.app.ApplicationProvider
import com.yonn2222.zapp.data.catalog.FakeAnswer
import com.yonn2222.zapp.data.catalog.fakeHttpClient
import com.yonn2222.zapp.data.library.Quality
import com.yonn2222.zapp.data.profiles.ActiveProfile
import com.yonn2222.zapp.data.settings.AppSettings
import com.yonn2222.zapp.data.settings.AudioChoice
import java.io.IOException
import java.util.concurrent.CopyOnWriteArrayList
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

private const val ADDRESS = "https://example.com/main.m3u8"

private val chosenParts = setOf(
	"main.m3u8",
	"v720_h264.m3u8", "v720_h264.part",
	"audio_de.m3u8", "audio_de.part",
	"subtitles_de.m3u8", "subtitles_de.part",
	"subtitles_fr.m3u8", "subtitles_fr.part"
)

@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class)
class DownloadStreamsTest {

	private val context = ApplicationProvider.getApplicationContext<Context>()
	private val settings = AppSettings(context, ActiveProfile(context))
	private val requestedFiles = CopyOnWriteArrayList<String>()
	private val mainPlaylist = javaClass.getResource("/download/arte-stream.m3u8")!!.readText()

	private var answers = mapOf("main.m3u8" to mainPlaylist)
	private var brokenFile: String? = null

	private lateinit var cache: Cache
	private lateinit var streams: DownloadStreams

	@Before
	fun setUp() {
		cache = createStreamCache(context)
		streams = DownloadStreams(fakeHttpClient { answer(it.url.pathSegments.last()) }, settings) { cache }
	}

	@After
	fun tearDown() = cache.release()

	@Test
	fun onlyTheChosenPartsAreLoadedAndDeletingFreesTheStorage() = runBlocking {
		val stream = streams.choose(ADDRESS, Quality.Medium)
		streams.load(stream) { _, _, _ -> }

		assertEquals(chosenParts, requestedFiles.toSet())
		assertFalse(streams.isDeleted(stream))

		streams.delete(stream)

		assertTrue(streams.isDeleted(stream))
		assertEquals(0, cache.cacheSpace)
	}

	@Test
	fun brokenDownloadGoesOnWithoutLoadingFinishedPartsAgain() = runBlocking {
		val stream = streams.choose(ADDRESS, Quality.Medium)
		brokenFile = "subtitles_fr.part"
		assertThrows(IOException::class.java) { runBlocking { streams.load(stream) { _, _, _ -> } } }

		brokenFile = null
		requestedFiles.clear()
		streams.load(stream) { _, _, _ -> }

		assertEquals(listOf("subtitles_fr.part"), requestedFiles)
	}

	@Test
	fun lowerQualityIsTakenIfTheChosenOneIsMissing() = runBlocking {
		assertEquals("0.0.0", keyOfPicture(Quality.Low))
		assertEquals("0.0.2", keyOfPicture(Quality.Medium))
		assertEquals("0.0.1", keyOfPicture(Quality.High))

		answers = mapOf("main.m3u8" to mainPlaylist.replace("1280x720", "2560x1440"))
		assertEquals("0.0.0", keyOfPicture(Quality.Medium))

		answers = mapOf("main.m3u8" to mainPlaylist.replace("768x432", "960x540"))
		assertEquals("0.0.0", keyOfPicture(Quality.Low))
	}

	@Test
	fun originalAudioIsStoredWithoutDescription() = runBlocking {
		settings.audio.set(AudioChoice.Original)

		assertEquals("0.1.3", streams.choose(ADDRESS, Quality.Medium).keys[1].toString())
	}

	@Test
	fun libraryKeepsEverythingNeededToPlayTheStream() {
		val stream = runBlocking { streams.choose("$ADDRESS?part=1", Quality.High) }

		assertEquals(stream, StoredStream.fromPath(stream.path))
		assertEquals(StoredStream(ADDRESS, emptyList()), StoredStream.fromPath("$ADDRESS#"))
		assertEquals(null, StoredStream.fromPath("/storage/emulated/0/Movies/video.mp4"))
		assertEquals(null, StoredStream.fromPath(ADDRESS))
	}

	@Test
	fun liveAndEncryptedStreamsAreRefused() {
		val drm = "#EXT-X-SESSION-KEY:METHOD=SAMPLE-AES-CTR," +
			"KEYFORMAT=\"urn:uuid:edef8ba9-79d6-4ace-a3c8-27dcd51d21ed\",URI=\"data:text/plain;base64,AAAA\""

		assertRefused(mediaPlaylist("live").replace("#EXT-X-ENDLIST", ""))
		assertRefused("$mainPlaylist\n$drm")
	}

	@Test
	fun protectionThatOnlyThePictureNamesIsFound() = runBlocking<Unit> {
		val picture = streams.choose(ADDRESS, Quality.Medium).let { requestedFiles.last() }
		val key = "#EXT-X-KEY:METHOD=SAMPLE-AES-CTR," +
			"KEYFORMAT=\"urn:uuid:edef8ba9-79d6-4ace-a3c8-27dcd51d21ed\",URI=\"data:text/plain;base64,AAAA\""
		answers = answers + (picture to mediaPlaylist(picture).replace("#EXTINF", "$key\n#EXTINF"))

		assertThrows(DownloadFailedException::class.java) {
			runBlocking { streams.choose(ADDRESS, Quality.Medium) }
		}
	}

	private fun assertRefused(playlist: String) {
		answers = mapOf("main.m3u8" to playlist)

		val exception = assertThrows(DownloadFailedException::class.java) {
			runBlocking { streams.choose(ADDRESS, Quality.Medium) }
		}
		assertEquals(DownloadError.Gone, exception.error)
	}

	private suspend fun keyOfPicture(quality: Quality) = streams.choose(ADDRESS, quality).keys.first().toString()

	private fun answer(file: String): FakeAnswer {
		requestedFiles += file

		if (file == brokenFile) {
			throw IOException("Connection is broken.")
		}
		return FakeAnswer(200, answers[file] ?: if (file.endsWith(".m3u8")) mediaPlaylist(file) else "content")
	}

	private fun mediaPlaylist(file: String) = """
		#EXTM3U
		#EXT-X-TARGETDURATION:4
		#EXTINF:4,
		${file.removeSuffix(".m3u8")}.part
		#EXT-X-ENDLIST
	""".trimIndent()
}

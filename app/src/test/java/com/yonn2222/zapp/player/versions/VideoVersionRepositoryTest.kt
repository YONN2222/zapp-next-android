package com.yonn2222.zapp.player.versions

import androidx.test.core.app.ApplicationProvider
import com.google.gson.Gson
import com.yonn2222.zapp.AutoCloseKoinTest
import com.yonn2222.zapp.data.library.MediathekShow
import com.yonn2222.zapp.data.search.api.IMediathekApiService
import com.yonn2222.zapp.data.search.api.result.MediathekAnswer
import com.yonn2222.zapp.data.search.api.result.MediathekAnswerResult
import com.yonn2222.zapp.data.search.api.result.QueryInfoResult
import com.yonn2222.zapp.player.VideoInfo
import com.yonn2222.zapp.player.versions.api.ArdShow
import com.yonn2222.zapp.player.versions.api.ArteShow
import com.yonn2222.zapp.player.versions.api.IBroadcasterApiService
import java.io.IOException
import kotlinx.coroutines.test.runTest
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.mockito.kotlin.any
import org.mockito.kotlin.mock
import org.mockito.kotlin.whenever
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "de")
class VideoVersionRepositoryTest : AutoCloseKoinTest() {

	private val broadcasterApi: IBroadcasterApiService = mock()
	private val mediathekApi: IMediathekApiService = mock()
	private val repository = VideoVersionRepository(
		ApplicationProvider.getApplicationContext(),
		broadcasterApi,
		mediathekApi
	)

	@Test
	fun ardVersionsAreGroupedByLanguageAndKind() = runTest {
		val json = """{"widgets": [{}, {"mediaCollection": {"embedded": {
			"streams": [
				{"kind": "main", "media": [
					${ardFile("de_1080", 1080, "standard", "deu")},
					${ardFile("de_720", 720, "standard", "deu")},
					${ardFile("en_1080", 1080, "standard", "eng")},
					${ardFile("en_360", 360, "standard", "eng")},
					${ardFile("en_270", 270, "standard", "eng")},
					${ardFile("en_720", 720, "standard", "eng")},
					${ardFile("ad_720", 720, "audio-description", "deu")},
					${ardFile("hls", 1080, "standard", "fra", "application/vnd.apple.mpegurl")}
				]},
				{"kind": "sign-language", "media": [${ardFile("dgs_720", 720, "standard", "deu")}]}
			],
			"subtitles": [{"kind": "closed-captions", "languageCode": "deu", "sources": [
				{"kind": "webvtt", "url": "sub.vtt"}, {"kind": "ebutt", "url": "sub"}
			]}]
		}}}]}"""
		whenever(broadcasterApi.getArdShow("abc"))
			.thenReturn(Gson().fromJson(json, ArdShow::class.java))

		val versions = repository.getVersions(
			videoInfo("Film", "de_720", "https://www.ardmediathek.de/video/abc")
		)!!

		assertEquals(
			listOf("Deutsch", "Deutsch (Audiodeskription)", "Deutsch (Gebärdensprache)", "Englisch"),
			versions.selectable.map { it.label }
		)
		assertEquals("Deutsch", versions.current?.label)

		val english = versions.selectable[3]
		assertEquals("en_360", english.urlLowestQuality)
		assertEquals("en_720", english.url)
		assertEquals("en_1080", english.urlHighestQuality)
		assertEquals("sub", english.subtitles.single().url)
		assertEquals("Deutsch (für Hörgeschädigte)", english.subtitles.single().label)
	}

	@Test
	fun arteUsesMultiLanguageStreamAndKeepsOpenedLanguage() = runTest {
		val json = """{"data": {"attributes": {"streams": [{"url": "all.m3u8", "versions": [
			{"code": "VA", "audioLanguage": "de", "subtitleLanguage": "und"},
			{"code": "VOF-STA", "audioLanguage": "fr", "subtitleLanguage": "de"}
		]}]}}}"""
		whenever(broadcasterApi.getArteShow("120086-055-A"))
			.thenReturn(Gson().fromJson(json, ArteShow::class.java))
		val website = "https://www.arte.tv/de/videos/120086-055-A/stadt-land-kunst/"

		val french = repository.getVersions(videoInfo("Film", "x/VOF-STA/y", website))!!
		assertEquals("all.m3u8", french.current?.url)
		assertEquals("fr", french.current?.audioLanguage)
		assertEquals("de", french.current?.subtitleLanguage)

		val german = repository.getVersions(videoInfo("Film", "x/VA/y", website))!!
		assertEquals("de", german.current?.audioLanguage)
		assertNull(german.current?.subtitleLanguage)
	}

	@Test
	fun otherChannelsUseShowsOfTheSameWebsite() = runTest {
		val website = "https://www.zdf.de/filme/magic-mike"
		val shows = listOf(
			show("Magic Mike (S01/E02) (Englisch)", "en", website),
			show("Magic Mike (S01/E02)", "de", website),
			show("Magic Mike (S01/E03)", "other episode", "https://www.zdf.de/filme/other"),
			show("Interview", "other video", website),
		)
		whenever(mediathekApi.listShows(any())).thenReturn(answer(shows))

		val versions = repository.getVersions(
			videoInfo("Magic Mike (S01/E02) (Englisch)", "en", website)
		)!!

		assertEquals(listOf("Standard", "Englisch"), versions.selectable.map { it.label })
		assertEquals("Englisch", versions.current?.label)
	}

	@Test
	fun versionsOnDifferentWebsitesNeedTheSameDuration() = runTest {
		val shows = listOf(
			show("Schneekönigin (AD)", "ad", "https://www.kika.de/ad", "5137"),
			show("Schneekönigin", "de", "https://www.kika.de/de", "5137", "sub"),
			show("Schneekönigin (Trailer)", "trailer", "https://www.kika.de/trailer", "60"),
			show("Schneekönigin und Freunde", "other", "https://www.kika.de/other", "5137"),
		)
		whenever(mediathekApi.listShows(any())).thenReturn(answer(shows))

		val versions = repository.getVersions(
			videoInfo("Schneekönigin", "de", "https://www.kika.de/de")
		)!!

		assertEquals(listOf("Standard", "Audiodeskription"), versions.selectable.map { it.label })
		assertEquals("sub", versions.selectable[1].subtitles.single().url)
	}

	@Test
	fun srfMainStreamIsOnlyUsedForMultipleLanguages() = runTest {
		val website = "https://www.srf.ch/play/tv/sendung"
		val videoInfo = videoInfo("Film", "https://srf/film.csmil/index-f1-v1-a1.m3u8", website)
		val german = """#EXT-X-MEDIA:TYPE=AUDIO,GROUP-ID="a",LANGUAGE="de",NAME="Deutsch""""
		val english = """#EXT-X-MEDIA:TYPE=AUDIO,GROUP-ID="a",LANGUAGE="en",NAME="English""""
		val mainStreamUrl = "https://srf/film.csmil/master.m3u8"
		whenever(mediathekApi.listShows(any())).thenReturn(answer(emptyList()))

		whenever(broadcasterApi.getHlsPlaylist(mainStreamUrl))
			.thenReturn("$german\n$english".toResponseBody())
		assertEquals(mainStreamUrl, repository.getVersions(videoInfo)?.current?.url)

		whenever(broadcasterApi.getHlsPlaylist(mainStreamUrl))
			.thenReturn("$german\n$german".toResponseBody())
		assertNull(repository.getVersions(videoInfo))
	}

	@Test
	fun ardVersionOfAnAdaptiveStreamIsFoundByItsFile() = runTest {
		val json = """{"widgets": [{"mediaCollection": {"embedded": {
			"streams": [{"kind": "main", "media": [
				${ardFile("de_720", 720, "standard", "deu")},
				${ardFile("ad_720", 720, "audio-description", "deu")}
			]}],
			"subtitles": [{"kind": "normal", "languageCode": "deu", "sources": [{"kind": "ebutt", "url": "sub"}]}]
		}}}]}"""
		whenever(broadcasterApi.getArdShow("abc"))
			.thenReturn(Gson().fromJson(json, ArdShow::class.java))
		val videoInfo = videoInfo("Film", "master.m3u8", "https://www.ardmediathek.de/video/abc")
			.copy(fileUrl = "de_720")

		val versions = repository.getVersions(videoInfo)!!

		assertEquals("Deutsch", versions.current?.label)
		assertEquals("master.m3u8", versions.current?.url)
		assertEquals("sub", versions.current?.subtitles?.single()?.url)
		assertEquals(versions.current, versions.selectable.first())
	}

	@Test
	fun mediathekVersionOfAnAdaptiveStreamIsFoundByItsFile() = runTest {
		val website = "https://www.zdf.de/film"
		whenever(mediathekApi.listShows(any())).thenReturn(
			answer(listOf(show("Film", "film.mp4", website), show("Film (Englisch)", "english.mp4", website)))
		)
		val videoInfo = videoInfo("Film", "master.m3u8", website).copy(fileUrl = "film.mp4")

		val versions = repository.getVersions(videoInfo)!!

		assertEquals("master.m3u8", versions.current?.url)
		assertEquals(listOf("master.m3u8", "english.mp4"), versions.selectable.map { it.url })
	}

	@Test
	fun mediathekVersionWithOtherAddressesIsFoundByItsTitle() = runTest {
		val website = "https://www.zdf.de/film"
		whenever(mediathekApi.listShows(any())).thenReturn(
			answer(listOf(show("Film (Englisch)", "english.mp4", website), show("Film", "film.mp4", website)))
		)

		val versions = repository.getVersions(videoInfo("Film", "master.m3u8", website))!!

		assertEquals("master.m3u8", versions.current?.url)
		assertEquals(versions.current, versions.selectable.first())
	}

	@Test
	fun ardVideoWithoutGermanSoundStartsWithGermanSubtitles() = runTest {
		val website = "https://www.ardmediathek.de/video/abc"
		val json = """{"widgets": [{"mediaCollection": {"embedded": {
			"streams": [{"kind": "main", "media": [
				${ardFile("en_720", 720, "standard", "eng")}, ${ardFile("de_720", 720, "standard", "deu")}
			]}]}}}]}"""
		whenever(broadcasterApi.getArdShow("abc")).thenReturn(Gson().fromJson(json, ArdShow::class.java))

		assertEquals("deu", repository.getVersions(videoInfo("Film", "en_720", website))?.current?.subtitleLanguage)
		assertNull(repository.getVersions(videoInfo("Film", "de_720", website))?.current?.subtitleLanguage)
	}

	@Test
	fun arteKeepsTheOpenedStreamIfThereIsOnePerLanguage() = runTest {
		val json = """{"data": {"attributes": {"streams": [
			{"url": "original.m3u8", "versions": []}, {"url": "german.m3u8", "versions": []}
		]}}}"""
		whenever(broadcasterApi.getArteShow("120086-055-A"))
			.thenReturn(Gson().fromJson(json, ArteShow::class.java))

		val versions = repository.getVersions(
			videoInfo("Film", "german.m3u8", "https://www.arte.tv/de/videos/120086-055-A/film/")
		)!!

		assertEquals("german.m3u8", versions.current?.url)
	}

	@Test
	fun networkErrorsAreIgnored() = runTest {
		whenever(broadcasterApi.getArdShow(any())).thenAnswer { throw IOException() }

		assertNull(
			repository.getVersions(videoInfo("", "", "https://www.ardmediathek.de/video/abc"))
		)
	}

	private fun ardFile(
		url: String,
		height: Int,
		audioKind: String,
		language: String,
		mimeType: String = "video/mp4"
	): String {
		return """{"url": "$url", "mimeType": "$mimeType", "maxVResolutionPx": $height,
			"audios": [{"kind": "$audioKind", "languageCode": "$language"}]}"""
	}

	private fun videoInfo(title: String, url: String, websiteUrl: String): VideoInfo {
		return VideoInfo(title = title, url = url, websiteUrl = websiteUrl, channel = "ZDF")
	}

	private fun answer(shows: List<MediathekShow>): MediathekAnswer {
		return MediathekAnswer(result = MediathekAnswerResult(shows, QueryInfoResult(0)))
	}

	private fun show(
		title: String,
		url: String,
		websiteUrl: String,
		duration: String? = null,
		subtitleUrl: String? = null
	): MediathekShow {
		return MediathekShow(
			apiId = url,
			title = title,
			channel = "ZDF",
			videoUrl = url,
			websiteUrl = websiteUrl,
			duration = duration,
			subtitleUrl = subtitleUrl
		)
	}
}

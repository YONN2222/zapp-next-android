package com.yonn2222.zapp.player.versions

import android.content.Context
import com.google.gson.JsonParseException
import com.yonn2222.zapp.data.search.api.IMediathekApiService
import com.yonn2222.zapp.data.search.api.request.MediathekChannel
import com.yonn2222.zapp.data.search.api.request.QueryRequest
import com.yonn2222.zapp.player.VideoInfo
import com.yonn2222.zapp.player.versions.api.IBroadcasterApiService
import java.io.IOException
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import retrofit2.HttpException
import timber.log.Timber

private val SRF_SINGLE_STREAM = "/index-[^/]*\\.m3u8".toRegex()
private val HLS_AUDIO_LANGUAGE = "TYPE=AUDIO.*LANGUAGE=\"([^\"]*)\"".toRegex()

/**
 * Finds all languages of a show. See docs/sprachen-und-untertitel.md for
 * details about the data sources.
 */
class VideoVersionRepository(
	private val context: Context,
	private val broadcasterApi: IBroadcasterApiService,
	private val mediathekApi: IMediathekApiService
) {

	/**
	 * @return null if there is nothing known about this video
	 */
	suspend fun getVersions(videoInfo: VideoInfo): VideoVersions? {
		val websiteUrl = videoInfo.websiteUrl?.toHttpUrlOrNull()

		if (websiteUrl == null || videoInfo.isOfflineVideo) {
			return null
		}

		return try {
			when (websiteUrl.host.removePrefix("www.")) {
				"ardmediathek.de" -> getArdVersions(videoInfo, websiteUrl)
				"arte.tv" -> getArteVersions(videoInfo, websiteUrl)
				"srf.ch" -> getSrfVersions(videoInfo)
				else -> getMediathekVersions(videoInfo)
			}
		} catch (e: IOException) {
			Timber.w(e)
			null
		} catch (e: HttpException) {
			Timber.w(e)
			null
		} catch (e: JsonParseException) {
			Timber.w(e)
			null
		}
	}

	private suspend fun getArdVersions(videoInfo: VideoInfo, websiteUrl: HttpUrl): VideoVersions? {
		val id = websiteUrl.pathSegments.last { it.isNotEmpty() }
		val media = broadcasterApi.getArdShow(id)
			.widgets
			?.firstNotNullOfOrNull { it.mediaCollection?.embedded }
			?: return null

		return findArdVersions(context, media, videoInfo)
	}

	/**
	 * ARTE mostly has one stream containing all languages, some films have one per language.
	 */
	private suspend fun getArteVersions(videoInfo: VideoInfo, websiteUrl: HttpUrl): VideoVersions? {
		// e.g. https://www.arte.tv/de/videos/120086-055-A/stadt-land-kunst/
		val id = websiteUrl.pathSegments.getOrNull(2) ?: return null
		val streams = broadcasterApi.getArteShow(id).data?.attributes?.streams.orEmpty()
		val stream = streams.find { videoInfo.isSameVersion(it.url) }
			?: streams.firstOrNull()
			?: return null

		val openedVersion = stream.versions?.find { "/${it.code}/" in videoInfo.url }

		return VideoVersions(
			selectable = emptyList(),
			current = VideoVersion(
				label = videoInfo.title,
				url = stream.url,
				audioLanguage = openedVersion?.audioLanguage.takeIfKnownLanguage(),
				subtitleLanguage = openedVersion?.subtitleLanguage.takeIfKnownLanguage()
			)
		)
	}

	private suspend fun getMediathekVersions(videoInfo: VideoInfo): VideoVersions? {
		val channel = MediathekChannel.entries.find { it.title == videoInfo.channel || it.apiId == videoInfo.channel } ?: return null
		val query = QueryRequest()
			.setChannels(listOf(channel))
			.setQueryString(videoInfo.title.replace(TITLE_SUFFIX, ""))
			.apply { size = 100 }
		val shows = mediathekApi.listShows(query).result?.results.orEmpty()

		return findMediathekVersions(context, shows.filter { it.channel == channel.apiId }, videoInfo)
	}

	/**
	 * MediathekView only knows the stream of a single quality and language. The main stream
	 * contains all languages, but does not exist for each show.
	 */
	private suspend fun getSrfVersions(videoInfo: VideoInfo): VideoVersions? {
		val versions = getMediathekVersions(videoInfo)

		if (versions != null && versions.selectable.size > 1) {
			return versions
		}

		val mainStreamUrl = videoInfo.url.replace(SRF_SINGLE_STREAM, "/master.m3u8")
		val mainStream = broadcasterApi.getHlsPlaylist(mainStreamUrl).string()
		val audioLanguages = HLS_AUDIO_LANGUAGE.findAll(mainStream).map { it.groupValues[1] }.toSet()

		if (audioLanguages.size < 2) {
			return versions
		}

		return VideoVersions(
			selectable = emptyList(),
			current = VideoVersion(
				label = videoInfo.title,
				url = mainStreamUrl,
				subtitles = videoInfo.subtitles
			)
		)
	}

	private fun String?.takeIfKnownLanguage(): String? {
		return takeUnless { it.isNullOrEmpty() || it == "und" }
	}
}

package com.yonn2222.zapp.data.catalog.ard

import com.yonn2222.zapp.data.catalog.AgeBlockedException
import com.yonn2222.zapp.data.catalog.CatalogItem
import com.yonn2222.zapp.data.catalog.GeoBlockedException
import com.yonn2222.zapp.data.catalog.availableFromForAge
import com.yonn2222.zapp.data.catalog.minimumAge
import com.yonn2222.zapp.data.library.MediathekShow
import com.yonn2222.zapp.data.search.api.request.MediathekChannel
import org.joda.time.DateTime
import java.io.IOException

// Mapping of a single video to a playable show.

/** Widest MP4 that still counts as the normal quality, everything above is high quality. */
private const val MEDIUM_QUALITY_WIDTH = 960
private const val LANGUAGE_GERMAN = "deu"

/**
 * @throws AgeBlockedException if the video is only available at night
 * @throws GeoBlockedException if the video is not available in this country
 */
fun toShow(page: ArdPage, item: CatalogItem): MediathekShow {
	val player = page.widgets.orEmpty().find { it.type?.startsWith("player_") == true }
		?: throw IOException("Video has no player.")
	val playback = player.mediaCollection?.embedded

	checkAge(page, player)

	val media = mainMedia(playback)

	val hlsUrl = media.lastOrNull { it.mimeType == "application/vnd.apple.mpegurl" }?.url
	val mp4s = media.filter { it.mimeType == "video/mp4" }
	val medium = mp4s.lastOrNull { (it.maxHResolutionPx ?: 0) <= MEDIUM_QUALITY_WIDTH }
		?: mp4s.firstOrNull()

	val videoUrl = medium?.url ?: hlsUrl
	if (videoUrl == null) {
		// "geo blocked" alone only means that the video is restricted to some countries
		if (playback?.isGeoBlocked == true || player.geoblocked == true) {
			throw GeoBlockedException()
		}
		throw IOException("Video has no stream.")
	}

	val title = player.title?.let(::mainTitle) ?: item.title
	val publisher = player.publicationService?.name ?: page.publicationService?.name

	return MediathekShow(
		apiId = item.libraryId,
		topic = (player.show?.title ?: playback?.meta?.seriesTitle)?.let(::mainTitle) ?: title,
		title = title,
		description = player.synopsis,
		channel = publisher?.let(::toChannel) ?: item.channel ?: MediathekChannel.Ard.apiId,
		timestamp = player.broadcastedOn?.let { (DateTime.parse(it).millis / 1000).toInt() } ?: 0,
		duration = playback?.meta?.durationSeconds?.toString(),
		websiteUrl = "https://www.ardmediathek.de/video/${item.id}",
		subtitleUrl = subtitleUrl(playback),
		videoUrl = videoUrl,
		videoUrlLow = mp4s.firstOrNull()?.url.takeIf { it != medium?.url },
		videoUrlHd = mp4s.lastOrNull { (it.maxHResolutionPx ?: 0) > MEDIUM_QUALITY_WIDTH }?.url
			.takeIf { it != medium?.url },
		imageUrl = landscapeImageUrl(player.image),
		hlsUrl = hlsUrl,
		minimumAge = minimumAge(player.maturityContentRating ?: page.fskRating)
	)
}

/** @return files with the normal German sound, or those of another language if there are none */
private fun mainMedia(playback: ArdPlayback?): List<ArdMedia> {
	val mediaByLanguage = playback?.streams.orEmpty()
		.filter { it.kind == "main" }
		.flatMap { it.media.orEmpty() }
		.filter { it.audios?.firstOrNull()?.kind == "standard" && it.url?.startsWith("https://") == true }
		.sortedBy { it.maxHResolutionPx ?: 0 }
		.groupBy { it.audios!!.first().languageCode ?: LANGUAGE_GERMAN }

	return mediaByLanguage[LANGUAGE_GERMAN] ?: mediaByLanguage.values.firstOrNull().orEmpty()
}

private fun checkAge(page: ArdPage, player: ArdWidget) {
	val rating = player.mediaCollection?.embedded?.meta?.maturityContentRating

	if (player.blockedByFsk != true && rating?.isBlocked != true) {
		return
	}

	// the rating also comes as text like "FSK16"
	val age = rating?.age
		?: (player.maturityContentRating ?: page.fskRating)?.removePrefix("FSK")?.toIntOrNull()

	throw AgeBlockedException(availableFromForAge(age))
}

private fun subtitleUrl(playback: ArdPlayback?): String? {
	val subtitles = playback?.subtitles.orEmpty()
	val subtitle = subtitles.find { it.languageCode == LANGUAGE_GERMAN } ?: subtitles.firstOrNull()

	val sources = subtitle?.sources.orEmpty().filter { it.url?.startsWith("https://") == true }
	val source = sources.find { it.kind == "webvtt" } ?: sources.firstOrNull()

	return source?.url
}

package com.yonn2222.zapp.data.catalog.srf

import com.yonn2222.zapp.data.catalog.AgeBlockedException
import com.yonn2222.zapp.data.catalog.GeoBlockedException
import com.yonn2222.zapp.data.catalog.availableFromForAge
import com.yonn2222.zapp.data.library.MediathekShow
import java.io.IOException
import org.joda.time.DateTime

/**
 * @throws GeoBlockedException
 * @throws AgeBlockedException
 * @throws IOException if there is no stream
 */
fun SrfMediaComposition.toShow(videoId: String): MediathekShow {
	val chapter = chapterList.orEmpty().find { it.urn == chapterUrn } ?: throw IOException("No video for $videoId.")
	checkBlock(chapter.blockReason)

	val resources = chapter.resourceList.orEmpty().filter { it.isPlayable() }
	val streams = resources.filter { it.mimeType == "application/x-mpegURL" }
	val files = resources.filter { it.mimeType == "video/mp4" }

	val hlsUrl = (streams.find { it.quality == "HD" } ?: streams.firstOrNull())?.url
	val hdUrl = files.find { it.quality == "HD" }?.url
	val normalUrl = files.find { it.quality != "HD" }?.url ?: hdUrl
	val title = chapter.title ?: throw IOException("No title for $videoId.")

	return MediathekShow(
		apiId = videoId,
		topic = show?.title ?: title,
		title = title,
		description = chapter.description ?: chapter.lead,
		channel = "SRF",
		timestamp = chapter.date?.let { (DateTime.parse(it).millis / 1000).toInt() } ?: 0,
		duration = chapter.duration?.let { (it / 1000).toString() },
		websiteUrl = "https://www.srf.ch/play/tv/redirect/detail/$videoId",
		videoUrl = normalUrl ?: hlsUrl ?: throw IOException("No stream for $videoId."),
		videoUrlHd = hdUrl.takeIf { it != normalUrl },
		hlsUrl = hlsUrl
	)
}

/** @param reason for example "GEOBLOCK" or "AGERATING16" */
private fun checkBlock(reason: String?) {
	when {
		reason == null -> return
		reason == "GEOBLOCK" -> throw GeoBlockedException()
		reason.startsWith("AGERATING") -> {
			throw AgeBlockedException(availableFromForAge(reason.removePrefix("AGERATING").toIntOrNull()))
		}
		else -> throw IOException("Video is blocked: $reason")
	}
}

/** Without protected streams, streams that need a token and those that only have audio description. */
private fun SrfResource.isPlayable(): Boolean {
	val tracks = audioTrackList.orEmpty()

	return url?.startsWith("https://") == true &&
		(drmList == null || drmList.isEmpty()) &&
		(tokenType == null || tokenType == "NONE") &&
		(tracks.isEmpty() || tracks.any { it.isAudioDescription != true })
}

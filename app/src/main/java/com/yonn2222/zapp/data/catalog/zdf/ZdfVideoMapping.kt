package com.yonn2222.zapp.data.catalog.zdf

import com.yonn2222.zapp.data.catalog.AgeBlockedException
import com.yonn2222.zapp.data.catalog.availableFromForAge
import com.yonn2222.zapp.data.catalog.minimumAge
import com.yonn2222.zapp.data.library.MediathekShow
import java.io.IOException

private const val HD_HEIGHT = 720
private const val FULL_HD_HEIGHT = 1080
private const val NORMAL_HEIGHT = 540

/** For answers without a resolution, like those of KiKA. */
private val HEIGHT_OF_QUALITY = mapOf(
	"low" to 270,
	"med" to 360,
	"medium" to 360,
	"high" to 540,
	"veryhigh" to 540,
	"hd" to 720,
	"fhd" to 1080,
	"uhd" to 2160
)

private class Stream(val format: ZdfFormat, val quality: ZdfQuality, val track: ZdfTrack, val url: String) {
	val height = quality.highestVerticalResolution ?: HEIGHT_OF_QUALITY[quality.quality] ?: 0
}

val ZdfPtmd.isLimitedToCountries: Boolean
	get() = attributes?.geoLocation?.value.let { it != null && it != "none" }

/** Check this before loading the streams, they are not available while the video is blocked. */
fun ZdfVideo.checkAge() {
	if (availability?.fskBlocked != true) {
		return
	}

	// values look like "fsk16"
	val age = availability.vod?.fsk.orEmpty().filter { it.isDigit() }.toIntOrNull()

	throw AgeBlockedException(availableFromForAge(age))
}

fun ZdfVideo.toShow(ptmd: ZdfPtmd): MediathekShow {
	val videoTitle = teaser?.title ?: title ?: throw IOException("ZDF video has no title.")
	val streams = mainStreams(ptmd)

	val hlsUrl = streams
		.firstOrNull { it.format.mimeType == "application/x-mpegURL" && it.quality.quality == "auto" }
		?.url

	val files = streams
		.filter { it.format.mimeType == "video/mp4" }
		.filter { "progressive" in it.format.facets.orEmpty() }
		.filter { "restriction_useragent" !in it.format.facets.orEmpty() }
		.sortedBy { it.height }
	val normal = files.lastOrNull { it.height <= NORMAL_HEIGHT } ?: files.firstOrNull()
	val low = files.firstOrNull()?.takeIf { it.url != normal?.url }
	val hd = files.lastOrNull { it.height in HD_HEIGHT..FULL_HD_HEIGHT }

	val seconds = mainMedia()?.duration?.toLong()
		?: ptmd.attributes?.duration?.value?.let { milliseconds -> milliseconds / 1000 }

	return MediathekShow(
		apiId = canonical.orEmpty(),
		topic = smartCollection?.title ?: videoTitle,
		title = videoTitle,
		description = teaser?.description,
		channel = toChannel(mainMedia()?.tvService ?: contentOwner?.title) ?: "ZDF",
		timestamp = parseDate(editorialDate)?.let { (it.millis / 1000).toInt() } ?: 0,
		duration = seconds?.toString(),
		websiteUrl = sharingUrl,
		subtitleUrl = subtitleUrl(ptmd),
		videoUrl = normal?.url ?: hlsUrl ?: throw IOException("ZDF video has no playable stream."),
		videoUrlLow = low?.url,
		videoUrlHd = hd?.url,
		imageUrl = landscapeImageUrl,
		hlsUrl = hlsUrl,
		minimumAge = minimumAge(availability?.vod?.fsk)
	)
}

/** All https streams with the normal sound, German ones first. */
private fun mainStreams(ptmd: ZdfPtmd): List<Stream> {
	val streams = ptmd.priorityList.orEmpty()
		.flatMap { it?.formitaeten.orEmpty() }
		.filterNotNull()
		.flatMap { format ->
			format.qualities.orEmpty().filterNotNull().flatMap { quality ->
				quality.audio?.tracks.orEmpty().filterNotNull().mapNotNull { track ->
					val url = track.uri?.takeIf { it.startsWith("https://") }

					if (track.audioClass == "main" && url != null) Stream(format, quality, track, url) else null
				}
			}
		}

	val german = streams.filter { it.track.language == "deu" }
	return german.ifEmpty { streams }
}

private fun subtitleUrl(ptmd: ZdfPtmd): String? {
	val captions = ptmd.captions.orEmpty()
		.filterNotNull()
		.filter { it.uri?.startsWith("https://") == true }
		.sortedByDescending { it.language == "deu" }

	return (captions.firstOrNull { it.format == "webvtt" } ?: captions.firstOrNull())?.uri
}

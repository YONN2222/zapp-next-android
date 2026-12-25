package com.yonn2222.zapp.data.catalog.orf

import com.yonn2222.zapp.data.catalog.AgeBlockedException
import com.yonn2222.zapp.data.catalog.availableFromForAge
import com.yonn2222.zapp.data.library.MediathekShow
import java.io.IOException
import org.joda.time.DateTime
import org.joda.time.LocalTime

/** Adaptive streams first, then the single qualities from high to low. */
private val QUALITIES = listOf("QXA", "QXB", "Q8C", "Q6A", "Q4A")

/** Parts of the addresses of clips that only say why a video can not be played. */
private val PLACEHOLDERS = listOf("/Jugendschutz", "/no_drm_support", "/schwarzung")

/** Looks like "limited-20-06": playable from 20 to 6 o'clock. */
private val START_HOUR = Regex("limited-(\\d\\d)-")

/**
 * @throws AgeBlockedException
 * @throws IOException if there is no stream
 */
fun OrfEntry.toShow(videoId: String): MediathekShow {
	if (isAgeBlocked == true) {
		val startHour = START_HOUR.find(ageBlockType.orEmpty())?.groupValues?.get(1)?.toInt()
		throw AgeBlockedException(startHour?.let { LocalTime(it, 0) } ?: availableFromForAge(null))
	}

	val streamUrl = streamUrl() ?: throw IOException("No stream for $videoId.")
	val showTitle = title ?: throw IOException("No title for $videoId.")

	return MediathekShow(
		apiId = videoId,
		topic = seriesTitle ?: showTitle,
		title = showTitle,
		description = description,
		channel = "ORF",
		timestamp = date?.let { (DateTime.parse(it).millis / 1000).toInt() } ?: 0,
		duration = durationSeconds?.toString(),
		websiteUrl = websiteUrl,
		// ORF has no video files, so both addresses are the stream
		videoUrl = streamUrl,
		hlsUrl = streamUrl
	)
}

private fun OrfEntry.streamUrl(): String? {
	val streams = sources?.hls.orEmpty().filter { stream ->
		val url = stream.src.orEmpty()
		stream.isDrmProtected != true && url.startsWith("https://") && PLACEHOLDERS.none { it in url }
	}

	return QUALITIES.firstNotNullOfOrNull { quality -> streams.find { it.quality == quality }?.src }
}

package com.yonn2222.zapp.data.catalog.arte

import com.yonn2222.zapp.data.catalog.AgeBlockedException
import com.yonn2222.zapp.data.catalog.GeoBlockedException
import com.yonn2222.zapp.data.library.MediathekShow
import java.io.IOException
import org.joda.time.DateTime
import org.joda.time.DateTimeZone

/**
 * @param now time at which the video is going to be played
 * @throws GeoBlockedException
 * @throws AgeBlockedException
 * @throws IOException if there is no stream
 */
fun toShow(programId: String, config: ArtePlayerConfig, now: DateTime): MediathekShow {
	val attributes = config.data?.attributes ?: throw IOException("No player data for $programId.")

	if (attributes.restriction?.geoblocking?.restrictedArea == true) {
		throw GeoBlockedException()
	}

	checkTimeSlot(attributes.restriction?.timeSlot, now)

	val streamUrl = preferredStreamUrl(attributes.streams.orEmpty())
		?: throw IOException("No stream for $programId.")

	val metadata = attributes.metadata
	val title = metadata?.title ?: throw IOException("No title for $programId.")
	val begin = attributes.rights?.begin?.let(DateTime::parse)

	return MediathekShow(
		apiId = programId,
		topic = title,
		title = metadata.subtitle ?: title,
		description = metadata.description,
		channel = "ARTE",
		timestamp = begin?.let { (it.millis / 1000).toInt() } ?: 0,
		duration = metadata.duration?.seconds?.toString(),
		// the player finds the languages by the program id in this address
		websiteUrl = metadata.link?.url ?: "https://www.arte.tv/de/videos/$programId/",
		// ARTE has no video files, so both addresses are the stream
		videoUrl = streamUrl,
		imageUrl = metadata.images?.firstOrNull()?.url,
		hlsUrl = streamUrl
	)
}

private fun checkTimeSlot(timeSlot: ArtePlayerTimeSlot?, now: DateTime) {
	val start = timeSlot?.startDate?.let(DateTime::parse) ?: return
	val end = timeSlot.endDate?.let(DateTime::parse) ?: return

	if (now.isBefore(start) || now.isAfter(end)) {
		val germanStart = start.withZone(DateTimeZone.forID("Europe/Berlin"))
		throw AgeBlockedException(germanStart.toLocalTime())
	}
}

/**
 * There is either one stream with all languages or one stream per language.
 * German audio is preferred, then German subtitles, then the main version.
 */
private fun preferredStreamUrl(streams: List<ArtePlayerStream>): String? {
	return streams
		.sortedWith(compareBy({ languageRank(it) }, { it.slot }))
		.firstNotNullOfOrNull { it.url }
}

private fun languageRank(stream: ArtePlayerStream): Int {
	val versions = stream.versions.orEmpty()

	return when {
		versions.any { it.audioLanguage == "de" && it.audioDescription != true } -> 0
		versions.any { it.subtitleLanguage == "de" } -> 1
		else -> 2
	}
}

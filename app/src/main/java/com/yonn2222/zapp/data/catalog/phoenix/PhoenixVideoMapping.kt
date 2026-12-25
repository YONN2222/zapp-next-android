package com.yonn2222.zapp.data.catalog.phoenix

import com.yonn2222.zapp.data.catalog.AgeBlockedException
import com.yonn2222.zapp.data.catalog.availableFromForAge
import com.yonn2222.zapp.data.catalog.zdf.ZdfPtmd
import com.yonn2222.zapp.data.catalog.zdf.ZdfTeaserText
import com.yonn2222.zapp.data.catalog.zdf.ZdfTitle
import com.yonn2222.zapp.data.catalog.zdf.ZdfVideo
import com.yonn2222.zapp.data.catalog.zdf.toShow
import com.yonn2222.zapp.data.library.MediathekShow
import java.io.IOException
import org.joda.time.DateTime
import org.joda.time.DateTimeZone

private const val FIRST_RATED_AGE = 12
private const val END_OF_NIGHT = 6

/** @throws IOException if the article has no video, live streams do not count */
fun PhoenixArticle.videoId(): String {
	val video = paragraphs.orEmpty().find { it.type == "video-smubl" && it.subtype != "live" }
	return video?.content?.asString ?: throw IOException("Article has no video.")
}

/** phoenix uses the lists of streams of ZDF. */
fun PhoenixVideo.toShow(ptmd: ZdfPtmd): MediathekShow {
	val video = ZdfVideo(
		typeName = null,
		canonical = null,
		title = title,
		teaser = ZdfTeaserText(title, leadParagraph, imageWithoutLogo = null),
		contentOwner = ZdfTitle("PHOENIX"),
		video = null,
		countSeasons = null,
		editorialDate = editorialDate,
		contentType = null,
		currentMediaType = null,
		episodeInfo = null,
		smartCollection = ZdfTitle(brand?.title),
		availability = null,
		currentMedia = null,
		sharingUrl = websiteUrl
	)

	return video.toShow(ptmd)
}

/**
 * The answer only names the age, so the usual times of German television are used.
 *
 * @throws AgeBlockedException
 */
fun ZdfPtmd.checkAge(now: DateTime) {
	// values look like "fsk16" or "none"
	val age = attributes?.fsk?.value.orEmpty().removePrefix("fsk").toIntOrNull() ?: return
	val availableFrom = availableFromForAge(age)
	val hour = now.withZone(DateTimeZone.forID("Europe/Berlin")).hourOfDay

	if (age >= FIRST_RATED_AGE && hour in END_OF_NIGHT until availableFrom.hourOfDay) {
		throw AgeBlockedException(availableFrom)
	}
}

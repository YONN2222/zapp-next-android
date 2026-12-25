package com.yonn2222.zapp.data.catalog.dw

import com.yonn2222.zapp.data.catalog.Broadcaster
import com.yonn2222.zapp.data.catalog.CatalogItem
import com.yonn2222.zapp.data.catalog.CatalogItemKind
import com.yonn2222.zapp.data.catalog.SearchResult
import com.yonn2222.zapp.data.library.MediathekShow
import java.io.IOException
import org.joda.time.DateTime

/** Wider files are for the high quality. */
private const val NORMAL_WIDTH = 960

private val WIDTH = Regex("(\\d+)x\\d+")

/** @return null for audios, galleries, trailers and teasers without id or title */
fun DwTeaser.toSearchResult(): SearchResult? {
	val id = reference?.id
	val title = name?.trim()

	if (type != "VideoTeaser" || id == null || title == null || title.startsWith("Trailer") || title.endsWith("Trailer")) {
		return null
	}

	val item = CatalogItem(
		id = id,
		source = Broadcaster.Dw,
		kind = CatalogItemKind.Video,
		title = title,
		description = teaserText,
		channel = "DW",
		landscapeImageUrl = image?.sizes.orEmpty().maxByOrNull { it.width ?: 0 }?.url,
		durationSeconds = duration
	)
	return SearchResult(item, displayDate?.let(DateTime::parse))
}

/** @throws IOException if there is no stream */
fun DwDetail.toShow(videoId: String): MediathekShow {
	val media = mainContent?.sources.orEmpty().filter { it.url?.startsWith("https://") == true }
	val hlsUrl = media.find { it.format == "HLS" }?.url
	val files = media.filter { it.format == "mp4" }.sortedBy { it.width }
	val normalFile = files.lastOrNull { it.width <= NORMAL_WIDTH } ?: files.firstOrNull()
	val title = name ?: throw IOException("No title for $videoId.")

	return MediathekShow(
		apiId = videoId,
		topic = categoryName ?: title,
		title = title,
		description = teaser,
		channel = "DW",
		timestamp = displayDate?.let { (DateTime.parse(it).millis / 1000).toInt() } ?: 0,
		duration = mainContent?.duration?.toString(),
		websiteUrl = permaLink,
		videoUrl = normalFile?.url ?: hlsUrl ?: throw IOException("No stream for $videoId."),
		videoUrlLow = files.firstOrNull()?.takeIf { it != normalFile }?.url,
		videoUrlHd = files.lastOrNull()?.takeIf { it != normalFile }?.url,
		hlsUrl = hlsUrl
	)
}

private val DwMedia.width: Int
	get() = WIDTH.find(quality.orEmpty())?.groupValues?.get(1)?.toInt() ?: 0

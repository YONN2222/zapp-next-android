package com.yonn2222.zapp.data.catalog.srf

import com.google.gson.JsonPrimitive
import com.yonn2222.zapp.data.catalog.Broadcaster
import com.yonn2222.zapp.data.catalog.CatalogItem
import com.yonn2222.zapp.data.catalog.CatalogItemKind
import com.yonn2222.zapp.data.catalog.Episode
import com.yonn2222.zapp.data.catalog.EpisodePage
import com.yonn2222.zapp.data.catalog.Season
import com.yonn2222.zapp.data.catalog.completeSeason
import com.yonn2222.zapp.data.catalog.isVariantTitle
import com.yonn2222.zapp.data.catalog.showName
import okhttp3.HttpUrl.Companion.toHttpUrl
import org.joda.time.DateTime

/** SRF also writes them without brackets, like "Tagesschau in Gebärdensprache". */
private val VARIANT = Regex(
	"^Trailer|Audiodeskription|Gebärdensprache|mit gesprochenen Untertiteln|Originalversion",
	RegexOption.IGNORE_CASE
)

/** End of a title like "Das Kind (Staffel 1, Folge 6)". */
private val SEASON_AND_EPISODE = Regex("\\s*\\((Staffel \\d+), Folge (\\d+)\\)")

/** @return null for trailers, clips, variants and videos without id or title */
fun SrfMedia.toItem(): CatalogItem? {
	if (type != "EPISODE" || id == null || title == null || isVariant(title) || isVariant(show?.title.orEmpty())) {
		return null
	}

	return CatalogItem(
		id = id,
		source = Broadcaster.Srf,
		kind = CatalogItemKind.Video,
		title = title,
		subtitle = show?.title,
		description = lead ?: description,
		channel = "SRF",
		landscapeImageUrl = scaledImageUrl(imageUrl),
		durationSeconds = duration?.let { (it / 1000).toInt() }
	)
}

/** A series that is only there with single episodes becomes one card. Magazines name every edition differently, those stay. */
fun toItemsWithSeries(media: List<SrfMedia>): List<CatalogItem> {
	return media.mapNotNull { video ->
		val item = video.toItem() ?: return@mapNotNull null
		val show = video.show
		val isEpisode = show?.title != null && showName(show.title) == showName(item.title) &&
			media.count { it.show?.id == show.id } > 1
		val series = show?.takeIf { isEpisode }?.toItem() ?: return@mapNotNull item

		series.copy(landscapeImageUrl = series.landscapeImageUrl ?: item.landscapeImageUrl)
	}
}

/** @return null for radio shows, variants and shows without id or title */
fun SrfShow.toItem(): CatalogItem? {
	if (transmission == "RADIO" || id == null || title == null || isVariant(title)) {
		return null
	}

	return CatalogItem(
		id = id,
		source = Broadcaster.Srf,
		kind = CatalogItemKind.Series,
		title = title,
		description = lead,
		channel = "SRF",
		landscapeImageUrl = scaledImageUrl(imageUrl),
		portraitImageUrl = if (posterImageIsFallbackUrl == true) null else scaledImageUrl(posterImageUrl)
	)
}

/** The shows of one topic, those with the most episodes first. */
fun SrfShowList.itemsOfTopic(topicId: String): List<CatalogItem> {
	return data.orEmpty()
		.filter { it.topicList?.contains(JsonPrimitive(topicId)) == true }
		.sortedByDescending { it.numberOfEpisodes ?: 0 }
		.mapNotNull { it.toItem() }
}

fun SrfEpisodeComposition.toItems(): List<CatalogItem> = videos().mapNotNull { it.toItem() }

/** Only the titles tell the seasons, so shows with more than one page have none. */
fun SrfEpisodeComposition.toSeasons(showTitle: String): List<Season> {
	if (next != null) {
		return listOf(Season(showTitle, key = showTitle, firstPage = toEpisodePage()))
	}

	return videos()
		.groupBy { SEASON_AND_EPISODE.find(it.title.orEmpty())?.groupValues?.get(1) ?: showTitle }
		.map { (title, videos) ->
			Season(title, key = title, firstPage = completeSeason(title, videos.mapNotNull { it.toEpisode() }))
		}
}

fun SrfEpisodeComposition.toEpisodePage(): EpisodePage {
	return EpisodePage(videos().mapNotNull { it.toEpisode() }, next, isRunningShow = true)
}

private fun SrfEpisodeComposition.videos(): List<SrfMedia> {
	return episodeList.orEmpty().flatMap { it.mediaList.orEmpty() }
}

private fun SrfMedia.toEpisode(): Episode? {
	val item = toItem() ?: return null

	return Episode(
		item = item.copy(title = item.title.replace(SEASON_AND_EPISODE, "")),
		number = SEASON_AND_EPISODE.find(item.title)?.groupValues?.get(2)?.toInt(),
		availableUntil = validTo?.let(DateTime::parse),
		isBlocked = blockReason == "GEOBLOCK"
	)
}

/** The original images are huge, the server of SRG scales them. */
private fun scaledImageUrl(originalUrl: String?): String? {
	if (originalUrl == null) {
		return null
	}

	return "https://il.srgssr.ch/images/".toHttpUrl().newBuilder()
		.addQueryParameter("imageUrl", originalUrl)
		.addQueryParameter("format", "jpg")
		.addQueryParameter("width", "480")
		.build()
		.toString()
}

private fun isVariant(title: String): Boolean = isVariantTitle(title) || VARIANT.containsMatchIn(title)

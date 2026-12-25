package com.yonn2222.zapp.data.catalog.phoenix

import com.yonn2222.zapp.data.catalog.Broadcaster
import com.yonn2222.zapp.data.catalog.CatalogItem
import com.yonn2222.zapp.data.catalog.CatalogItemKind
import com.yonn2222.zapp.data.catalog.Episode
import com.yonn2222.zapp.data.catalog.EpisodePage
import com.yonn2222.zapp.data.catalog.SearchPage
import com.yonn2222.zapp.data.catalog.SearchResult
import com.yonn2222.zapp.data.catalog.isVariantTitle
import okhttp3.HttpUrl.Companion.toHttpUrl
import org.joda.time.DateTime
import org.joda.time.DateTimeZone
import org.joda.time.format.DateTimeFormat

private val VARIANT = Regex("Gebärdensprache|Audiodeskription|Originalfassung|Trailer", RegexOption.IGNORE_CASE)
private val VIDEO_ID = Regex("-a-(\\d+)\\.html")
private val SHOW_ID = Regex("-s-(\\d+)\\.html")

private val DATE_FORMAT = DateTimeFormat.forPattern("yyyy-MM-dd HH:mm:ss")
	.withZone(DateTimeZone.forID("Europe/Berlin"))

val PhoenixTeaser.showId: String?
	get() = SHOW_ID.find(link.orEmpty())?.groupValues?.get(1)

/** @return null for links to shows and for articles without a video */
fun PhoenixTeaser.toVideoItem(): CatalogItem? {
	val id = VIDEO_ID.find(link.orEmpty())?.groupValues?.get(1)

	if (hasVideo != true || id == null || title == null || isVariant(title) || isVariant(subtitle.orEmpty())) {
		return null
	}

	// the title is usually the name of the show, the subtitle that of the video
	val ownTitle = subtitle?.ifEmpty { null }

	return CatalogItem(
		id = id,
		source = Broadcaster.Phoenix,
		kind = CatalogItemKind.Video,
		title = ownTitle ?: title,
		subtitle = if (ownTitle != null) title else null,
		description = introduction?.ifEmpty { null },
		channel = "phoenix",
		landscapeImageUrl = imageUrl()
	)
}

fun PhoenixTeaser.toShowItem(): CatalogItem? {
	val id = showId

	if (id == null || title == null || isVariant(title)) {
		return null
	}

	return CatalogItem(
		id = id,
		source = Broadcaster.Phoenix,
		kind = CatalogItemKind.Series,
		title = title.trim(),
		channel = "phoenix",
		landscapeImageUrl = imageUrl()
	)
}

/** The lists have no numbers, the newest episode is the first one. */
fun PhoenixPage.toEpisodePage(): EpisodePage {
	val episodes = content?.items.orEmpty().mapNotNull { teaser ->
		teaser.toVideoItem()?.let { Episode(it, number = null, availableUntil = null) }
	}

	return EpisodePage(episodes, nextPagePath(), isRunningShow = true)
}

fun PhoenixPage.toSearchPage(): SearchPage {
	val results = content?.items.orEmpty().mapNotNull { teaser ->
		val publishedAt = teaser.publishedAt?.ifEmpty { null }?.let { DateTime.parse(it, DATE_FORMAT) }
		teaser.toVideoItem()?.let { SearchResult(it, publishedAt) }
	}

	return SearchPage(results, nextPagePath())
}

/** The path of the next search results contains spaces, which the server itself only accepts as plus. */
private fun PhoenixPage.nextPagePath(): String? = content?.nextPage?.ifEmpty { null }?.replace(' ', '+')

private fun PhoenixTeaser.imageUrl(): String? {
	return imagePath?.ifEmpty { null }?.let { PHOENIX_WEBSITE.toHttpUrl().resolve(it)?.toString() }
}

private fun isVariant(title: String): Boolean = isVariantTitle(title) || VARIANT.containsMatchIn(title)

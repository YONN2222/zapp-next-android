package com.yonn2222.zapp.data.catalog.ard

import com.yonn2222.zapp.data.catalog.Broadcaster
import com.yonn2222.zapp.data.catalog.CatalogItem
import com.yonn2222.zapp.data.catalog.CatalogItemKind
import com.yonn2222.zapp.data.catalog.SearchResult
import com.yonn2222.zapp.data.catalog.isVariantTitle
import com.yonn2222.zapp.data.catalog.minimumAge
import com.yonn2222.zapp.data.search.api.request.MediathekChannel
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import org.joda.time.DateTime

// Mapping of teasers to catalog items.

private val ROW_WIDGET_TYPES = setOf("stage", "gridlist", "extended_gridlist", "round")

private const val SUBTITLES = "UT"
private const val LANDSCAPE_WIDTH = 960
private const val PORTRAIT_WIDTH = 720

/** @return the address if it is safe to request, links of answers could point anywhere */
fun ardUrl(url: String?): HttpUrl? {
	return url?.toHttpUrlOrNull()?.takeIf { it.isHttps && it.host == "api.ardmediathek.de" }
}

/** Widgets of a page that can become rows, without navigation, banners and empty ones. */
fun rowWidgets(page: ArdPage): List<ArdWidget> {
	return page.widgets.orEmpty().filter { widget ->
		widget.type in ROW_WIDGET_TYPES &&
			widget.pagination?.totalElements != 0 &&
			ardUrl(widget.links?.self?.href) != null
	}
}

fun toItems(teasers: List<ArdTeaser>?): List<CatalogItem> {
	return teasers.orEmpty().mapNotNull(::toItem).distinctBy { it.id }
}

fun toSearchResults(teasers: List<ArdTeaser>, onlyWithSubtitles: Boolean): List<SearchResult> {
	return teasers
		.filter { !onlyWithSubtitles || SUBTITLES in it.binaryFeatures.orEmpty() }
		.mapNotNull { teaser ->
			toItem(teaser)?.let { SearchResult(it, teaser.broadcastedOn?.let(DateTime::parse)) }
		}
		// two searches find the same video
		.distinctBy { it.item.id }
}

/** @return null for variants, trailers, links to sub pages and incomplete teasers */
fun toItem(teaser: ArdTeaser): CatalogItem? {
	val id = teaser.links?.target?.id ?: return null
	val detailsUrl = teaser.links.target.href
	val url = ardUrl(detailsUrl) ?: return null
	val fullTitle = teaser.mediumTitle ?: teaser.shortTitle ?: teaser.longTitle ?: return null

	if (isVariantTitle(fullTitle) || teaser.coreAssetType == "EXTRA_TRAILER") {
		return null
	}

	val title = mainTitle(fullTitle)

	val kind = when (teaser.type) {
		"show" -> CatalogItemKind.Series
		"live" -> CatalogItemKind.Live
		"ondemand" -> CatalogItemKind.Video
		// a poster can show a film or a series
		"poster" -> if ("grouping" in url.pathSegments) CatalogItemKind.Series else CatalogItemKind.Video
		else -> return null
	}

	return CatalogItem(
		id = id,
		source = Broadcaster.Ard,
		kind = kind,
		title = title,
		subtitle = teaser.show?.title?.let(::mainTitle)?.takeIf { it != title } ?: titleAddition(fullTitle),
		channel = teaser.publicationService?.name?.let(::toChannel),
		landscapeImageUrl = landscapeImageUrl(teaser.images?.aspect16x9),
		portraitImageUrl = imageUrl(teaser.images?.aspect3x4, PORTRAIT_WIDTH),
		durationSeconds = teaser.duration,
		detailsUrl = detailsUrl,
		availableUntil = teaser.availableTo?.let(DateTime::parse),
		isForKids = teaser.isChildContent,
		minimumAge = minimumAge(teaser.maturityContentRating)
	)
}

/** @return the part before " | ", what follows is a kind of subtitle */
fun mainTitle(fullTitle: String): String = fullTitle.substringBefore(" | ").trim()

private fun titleAddition(fullTitle: String): String? {
	return fullTitle.substringAfter(" | ", "").trim().ifEmpty { null }
}

fun landscapeImageUrl(image: ArdImage?): String? {
	return imageUrl(image, LANDSCAPE_WIDTH)
}

private fun imageUrl(image: ArdImage?, width: Int): String? {
	return image?.src?.replace("{width}", width.toString())
}

/** @return the channel name the rest of the app uses, or the given name if there is none */
fun toChannel(publisher: String): String {
	val name = simplify(publisher).removeSuffix("fernsehen")

	val channel = when (name) {
		"daserste" -> MediathekChannel.Ard
		"arte" -> MediathekChannel.Arte
		"funk" -> MediathekChannel.Funk
		"radiobremen" -> MediathekChannel.RbTv
		else -> MediathekChannel.entries.find { simplify(it.apiId) == name }
	}

	return channel?.title ?: publisher
}

private fun simplify(name: String): String {
	return name.lowercase().replace(" ", "").replace("-", "")
}

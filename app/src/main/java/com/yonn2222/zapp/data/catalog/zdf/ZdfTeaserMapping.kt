package com.yonn2222.zapp.data.catalog.zdf

import com.yonn2222.zapp.data.catalog.Broadcaster
import com.yonn2222.zapp.data.catalog.CatalogItem
import com.yonn2222.zapp.data.catalog.CatalogItemKind
import com.yonn2222.zapp.data.catalog.CatalogRow
import com.yonn2222.zapp.data.catalog.CountryLimit
import com.yonn2222.zapp.data.catalog.Episode
import com.yonn2222.zapp.data.catalog.SearchPage
import com.yonn2222.zapp.data.catalog.SearchResult
import com.yonn2222.zapp.data.catalog.isVariantTitle
import com.yonn2222.zapp.data.catalog.minimumAge
import com.yonn2222.zapp.data.search.api.request.MediathekChannel
import org.joda.time.DateTime

fun ZdfHome.toRows(): List<CatalogRow> {
	return modules?.nodes.orEmpty()
		.filterNotNull()
		.filter { it.typeName == "StaticHorizontalCluster" }
		.mapNotNull { module ->
			val items = module.items?.nodes.toItems()

			if (module.id == null || module.title == null || items.isEmpty()) {
				null
			} else {
				CatalogRow(module.id, module.title, items)
			}
		}
}

fun List<ZdfTeaser?>?.toItems(): List<CatalogItem> {
	return orEmpty().filterNotNull().mapNotNull { it.toItem() }
}

/** @return null for teasers the app cannot open, like collection pages or links */
fun ZdfTeaser.toItem(): CatalogItem? {
	val typeName = typeName.orEmpty()

	return when {
		typeName == "Video" -> toVideoItem()
		typeName == "MovieSmartCollection" -> toFilmItem()
		typeName.endsWith("SmartCollection") -> toSeriesItem()
		else -> null
	}
}

/** For videos from queries which return only videos and so have no type name. */
fun ZdfVideo.toVideoItem(): CatalogItem? {
	if (contentType == "TRAILER" || isVariantTitle(title.orEmpty())) {
		return null
	}

	val isLive = currentMediaType?.contains("LIVE") == true
	val item = toCatalogItem(if (isLive) CatalogItemKind.Live else CatalogItemKind.Video) ?: return null
	val media = mainMedia()

	return item.copy(
		subtitle = smartCollection?.title?.takeIf { it != item.title },
		channel = toChannel(if (isLive) media?.tvService ?: contentOwner?.title else contentOwner?.title),
		durationSeconds = media?.duration,
		availableUntil = parseDate(availability?.vod?.visibleTo),
		minimumAge = minimumAge(availability?.vod?.fsk),
		countryLimit = toCountryLimit(media?.geoLocation)
	)
}

/** A film is shown with the texts of its collection, but plays its video. */
private fun ZdfTeaser.toFilmItem(): CatalogItem? {
	val videoItem = video?.toVideoItem() ?: return null
	val filmItem = toCatalogItem(CatalogItemKind.Video) ?: return null

	return filmItem.copy(
		id = videoItem.id,
		durationSeconds = videoItem.durationSeconds,
		availableUntil = videoItem.availableUntil,
		minimumAge = videoItem.minimumAge,
		countryLimit = videoItem.countryLimit
	)
}

private fun ZdfTeaser.toSeriesItem(): CatalogItem? {
	return toCatalogItem(CatalogItemKind.Series)?.copy(seasonCount = countSeasons?.takeIf { it > 0 })
}

private fun ZdfTeaser.toCatalogItem(kind: CatalogItemKind): CatalogItem? {
	val id = canonical ?: return null
	val name = teaser?.title ?: title ?: return null

	return CatalogItem(
		id = id,
		source = Broadcaster.Zdf,
		kind = kind,
		title = name,
		description = teaser?.description,
		channel = toChannel(contentOwner?.title),
		landscapeImageUrl = landscapeImageUrl
	)
}

val ZdfTeaser.landscapeImageUrl: String?
	get() = teaser?.imageWithoutLogo?.layouts?.run { dim1920X1080 ?: dim1280X720 ?: dim768X432 ?: dim384X216 }

/** Films and live streams have one main version, others are for example sign language. */
fun ZdfVideo.mainMedia(): ZdfMedia? {
	val media = currentMedia?.nodes.orEmpty().filterNotNull()
	return media.firstOrNull { it.vodMediaType == "DEFAULT" } ?: media.firstOrNull()
}

fun toChannel(name: String?): String? = name?.let(MediathekChannel::titleOf)

/** Other sources deliver the content of ARD and ARTE. */
fun ZdfSearch.toSearchPage(): SearchPage {
	val searchResults = results.orEmpty()
		.mapNotNull { it?.item }
		.filterNot { teaser ->
			val owner = teaser.contentOwner?.title.orEmpty()
			owner.startsWith("ARD", ignoreCase = true) || owner.startsWith("ARTE", ignoreCase = true)
		}
		.mapNotNull { teaser ->
			val date = teaser.editorialDate ?: teaser.video?.editorialDate
			teaser.toItem()?.let { SearchResult(it, parseDate(date)) }
		}

	return SearchPage(searchResults, pageInfo?.takeIf { it.hasNextPage == true }?.endCursor)
}

fun toEpisodes(videos: List<ZdfVideo?>): List<Episode> {
	return videos
		.filterNotNull()
		.mapNotNull { video ->
			val item = video.toVideoItem() ?: return@mapNotNull null

			Episode(
				item = item,
				number = video.episodeInfo?.episodeNumber,
				availableUntil = parseDate(video.availability?.vod?.visibleTo),
				publishedAt = parseDate(video.editorialDate),
				countryLimit = toCountryLimit(video.mainMedia()?.geoLocation)
			)
		}
}

/** Other regions like "EBU" are not clear enough to block anything. */
private fun toCountryLimit(region: String?): CountryLimit? = when (region?.uppercase()) {
	"DE" -> CountryLimit(setOf("DE"))
	"DACH" -> CountryLimit(setOf("DE", "AT", "CH"))
	else -> null
}

fun parseDate(text: String?): DateTime? {
	return try {
		text?.let { DateTime.parse(it) }
	} catch (e: IllegalArgumentException) {
		null
	}
}

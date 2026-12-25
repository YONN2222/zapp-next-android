package com.yonn2222.zapp.data.catalog.arte

import com.yonn2222.zapp.data.catalog.Broadcaster
import com.yonn2222.zapp.data.catalog.CatalogItem
import com.yonn2222.zapp.data.catalog.CatalogItemKind
import com.yonn2222.zapp.data.catalog.CatalogRow
import com.yonn2222.zapp.data.catalog.CountryLimit
import com.yonn2222.zapp.data.catalog.Episode
import com.yonn2222.zapp.data.catalog.EpisodePage
import com.yonn2222.zapp.data.catalog.SearchPage
import com.yonn2222.zapp.data.catalog.SearchResult
import com.yonn2222.zapp.data.catalog.completeSeason
import com.yonn2222.zapp.data.catalog.isRunningShow
import org.joda.time.DateTime

// the image server only knows some sizes and has none in 3:4, so portraits are 2:3
private const val LANDSCAPE_SIZE = "768x432"
private const val PORTRAIT_SIZE = "300x450"

/** The slider is a single teaser with an internal title, the others contain no videos. */
private val SKIPPED_TEMPLATES = setOf("slider-square", "single-newsletter", "text-linear")
private val PERSONAL_ZONES = setOf("favorites", "resume-watching")
private val COLLECTION_KINDS = setOf("TV_SERIES", "MAGAZINE", "TOPIC")

fun toRows(page: ArtePage): List<CatalogRow> {
	return page.zones.orEmpty().mapNotNull(::toRow)
}

private fun toRow(zone: ArteZone): CatalogRow? {
	val template = zone.displayOptions?.template.orEmpty()

	if (template in SKIPPED_TEMPLATES || template.startsWith("event-") || zone.code in PERSONAL_ZONES) {
		return null
	}

	val withPortrait = template.endsWith("portrait")
	val items = zone.content?.data.orEmpty().mapNotNull { toItem(it, withPortrait) }

	if (items.isEmpty()) {
		return null
	}

	return CatalogRow(
		id = zone.code ?: return null,
		title = zone.title?.trim() ?: return null,
		items = items,
		nextPage = zone.content?.pagination?.links?.next
	)
}

fun toSearchPage(content: ArteContent?): SearchPage {
	val results = content?.data.orEmpty().mapNotNull { teaser ->
		val item = toItem(teaser, withPortrait = false)
		item?.let { SearchResult(it, teaser.availability?.start?.let(DateTime::parse)) }
	}

	return SearchPage(results, content?.pagination?.links?.next)
}

/** @return null for links, trailers, clips and teasers without id or title */
fun toItem(teaser: ArteTeaser, withPortrait: Boolean): CatalogItem? {
	val code = teaser.kind?.code
	val isCollection = teaser.kind?.isCollection == true

	val kind = when {
		code == "SHOW" && !isCollection -> CatalogItemKind.Video
		code in COLLECTION_KINDS && isCollection -> CatalogItemKind.Series
		else -> return null
	}

	val imageUrl = teaser.mainImage?.url

	return CatalogItem(
		id = teaser.programId ?: return null,
		source = Broadcaster.Arte,
		kind = kind,
		title = teaser.title ?: return null,
		subtitle = teaser.subtitle,
		description = teaser.shortDescription,
		channel = "ARTE",
		landscapeImageUrl = imageUrl?.replace("__SIZE__", LANDSCAPE_SIZE),
		portraitImageUrl = if (withPortrait) imageUrl?.replace("__SIZE__", PORTRAIT_SIZE) else null,
		durationSeconds = teaser.duration,
		availableUntil = teaser.availability?.end?.let(DateTime::parse),
		minimumAge = teaser.ageRating,
		countryLimit = teaser.geoblocking?.let(::toCountryLimit)
	)
}

/**
 * Zones of a collection that contain its episodes: one per season,
 * or the list of all videos if there are no seasons.
 */
fun seasonZones(collection: ArtePage): List<ArteZone> {
	val zonesWithVideos = collection.zones.orEmpty().filter { zone ->
		zone.content?.data.orEmpty().any { it.kind?.code == "SHOW" }
	}
	val seasons = zonesWithVideos.filter { it.code.orEmpty().startsWith("collection_subcollection_") }

	return seasons.ifEmpty {
		zonesWithVideos.filter { it.code.orEmpty().startsWith("collection_videos_") }
	}
}

/** Title and description of the collection itself. */
fun collectionHeader(collection: ArtePage): ArteTeaser? {
	return collection.zones.orEmpty()
		.find { it.code.orEmpty().startsWith("collection_content_") }
		?.content?.data?.firstOrNull()
}

fun toEpisodePage(seasonTitle: String, content: ArteContent?, isFirstPage: Boolean): EpisodePage {
	val episodes = content?.data.orEmpty().mapNotNull(::toEpisode)
	val nextPage = content?.pagination?.links?.next

	if (isFirstPage && nextPage == null) {
		return completeSeason(seasonTitle, episodes)
	}

	return EpisodePage(episodes, nextPage, isRunningShow(seasonTitle, episodes, isSourceOrder = true))
}

private fun toEpisode(teaser: ArteTeaser): Episode? {
	val item = toItem(teaser, withPortrait = false) ?: return null

	if (item.kind != CatalogItemKind.Video) {
		return null
	}

	val number = teaser.episodeInfo?.episode
	// the title of a numbered episode is the name of the series, the subtitle is its own name
	val episodeTitle = if (number != null) teaser.subtitle else null

	return Episode(
		item = item.copy(title = episodeTitle ?: item.title, subtitle = null),
		number = number,
		availableUntil = teaser.availability?.end?.let(DateTime::parse),
		publishedAt = teaser.availability?.start?.let(DateTime::parse),
		countryLimit = teaser.geoblocking?.let(::toCountryLimit)
	)
}

/** Only the region Germany and France is exact, the others only tell who is left out. */
private fun toCountryLimit(geoblocking: ArteGeoblocking): CountryLimit? {
	val excluded = geoblocking.exclusion.orEmpty().toSet()

	return when {
		geoblocking.code == "DE_FR" -> CountryLimit(setOf("DE", "FR") + geoblocking.inclusion.orEmpty(), excluded)
		excluded.isEmpty() -> null
		else -> CountryLimit(excluded = excluded)
	}
}

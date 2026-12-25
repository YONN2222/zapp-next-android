package com.yonn2222.zapp.data.catalog.ard

import com.yonn2222.zapp.data.catalog.Episode
import okhttp3.HttpUrl
import org.joda.time.DateTime

// Mapping of a series to seasons and episodes.

private val SEASON_AND_EPISODE = Regex("\\(S\\d+/E(\\d+)\\)")
private val EPISODE_AT_START = Regex("^Folge (\\d+)")

/** Parts of a title that only repeat the number, like "Folge 3: " or " (S05/E03)". */
private val NUMBER_IN_TITLE = Regex("^Folge \\d+\\s*[:·|–-]\\s*|\\s*\\(S\\d+/E\\d+\\)")

/**
 * Lists that hold the episodes: one per season, without the lists of variants.
 * Series without seasons only have one list with everything.
 */
fun seasonWidgets(series: ArdPage): List<ArdWidget> {
	val widgets = series.widgets.orEmpty().filterNot(::isVariantList)
	val seasons = widgets.filter { it.compilationType == "itemsOfSeason" }

	if (seasons.isEmpty()) {
		return widgets.filter { it.compilationType == "itemsOfShow" }
	}

	return seasons
}

/** @return null for the list of all episodes */
fun seasonNumber(widgetUrl: HttpUrl): Int? = widgetUrl.queryParameter("seasonNumber")?.toIntOrNull()

fun pageCount(widget: ArdWidget): Int {
	val total = widget.pagination?.totalElements ?: return 1
	val pageSize = widget.pagination.pageSize?.takeIf { it > 0 } ?: return 1

	return (total + pageSize - 1) / pageSize
}

/** @return episodes without variants, trailers and extras */
fun toEpisodes(teasers: List<ArdTeaser>): List<Episode> {
	return teasers
		.filter { it.coreAssetType == "EPISODE" }
		.mapNotNull(::toEpisode)
}

private fun toEpisode(teaser: ArdTeaser): Episode? {
	val item = toItem(teaser) ?: return null
	val number = listOfNotNull(teaser.longTitle, teaser.mediumTitle, teaser.shortTitle)
		.firstNotNullOfOrNull(::episodeNumber)

	return Episode(
		// the app shows the number itself
		item = item.copy(title = item.title.replace(NUMBER_IN_TITLE, "").ifEmpty { item.title }),
		number = number,
		availableUntil = teaser.availableTo?.let(DateTime::parse),
		publishedAt = teaser.broadcastedOn?.let(DateTime::parse)
	)
}

fun episodeNumber(title: String): Int? {
	val match = SEASON_AND_EPISODE.find(title) ?: EPISODE_AT_START.find(title)
	return match?.groupValues?.get(1)?.toIntOrNull()
}

private fun isVariantList(widget: ArdWidget): Boolean {
	val url = ardUrl(widget.links?.self?.href) ?: return true

	return listOf("withAudiodescription", "withOriginalversion", "withOriginalWithSubtitle")
		.any { url.queryParameter(it) == "true" }
}

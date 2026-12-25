package com.yonn2222.zapp.data.catalog.orf

import com.yonn2222.zapp.data.catalog.Broadcaster
import com.yonn2222.zapp.data.catalog.CatalogItem
import com.yonn2222.zapp.data.catalog.CatalogItemKind
import com.yonn2222.zapp.data.catalog.CatalogRow
import com.yonn2222.zapp.data.catalog.Episode
import com.yonn2222.zapp.data.catalog.SearchResult
import com.yonn2222.zapp.data.catalog.Season
import com.yonn2222.zapp.data.catalog.SeriesDetails
import com.yonn2222.zapp.data.catalog.completeSeason
import com.yonn2222.zapp.data.catalog.isVariantTitle
import com.yonn2222.zapp.data.catalog.shortRow
import com.yonn2222.zapp.data.library.MediathekShow
import java.io.IOException
import org.joda.time.DateTime

private const val MAX_HOME_ROWS = 2

/** Value of [OrfEntry.allowedCountry]. */
const val ONLY_AUSTRIA = "austria"

/** Audio description and original version are videos of their own with such a title, trailers too. */
private val VARIANT_PREFIXES = listOf("AD |", "OV |", "Trailer")

/** Part of titles like "Charité 1831 (1/4): Wiedersehen". */
private val EPISODE_NUMBER = Regex("\\((\\d+)/\\d+\\)")

private val VIDEO_PAGE = Regex("on\\.orf\\.at/video/(\\d+)/")

/** Only the first lanes come with their videos, the headline connects the two. */
fun OrfPageData.toHomeRows(isInAustria: Boolean): List<CatalogRow> {
	val lists = entryLists()

	return lanes()
		.filter { it.type == "lane" && it.id != null && it.title != null }
		.mapNotNull { lane ->
			val entries = lists.find { it.headline == lane.title }?.items
			entries?.let { shortRow(lane.id!!, lane.title!!, it.mapNotNull { entry -> toVideoItem(entry, isInAustria) }) }
		}
		.filter { it.items.isNotEmpty() }
		.take(MAX_HOME_ROWS)
}

fun OrfPageData.toSeriesItems(): List<CatalogItem> = allEntries().mapNotNull(::toSeriesItem)

/** ORF has no seasons, every season is a series of its own. */
fun OrfPageData.toSeriesDetails(item: CatalogItem, isInAustria: Boolean): SeriesDetails {
	val series = entryWith("online_episode_count") ?: throw IOException("Page has no series.")
	val title = series.title ?: item.title
	// The page only holds the newest 20 videos, more would need the login data of the website
	val episodes = allEntries().mapNotNull { toEpisode(it, isInAustria) }

	return SeriesDetails(
		item = item.copy(description = series.description ?: item.description),
		seasons = listOf(Season(title, key = item.id, firstPage = completeSeason(title, episodes)))
	)
}

private fun OrfPageData.allEntries(): List<OrfEntry> = entryLists().flatMap { it.items.orEmpty() }

private fun toEpisode(entry: OrfEntry, isInAustria: Boolean): Episode? {
	return Episode(
		item = toVideoItem(entry, isInAustria) ?: return null,
		number = EPISODE_NUMBER.find(entry.title.orEmpty())?.groupValues?.get(1)?.toInt(),
		availableUntil = entry.availableUntil?.let(DateTime::parse)
	)
}

/** @return null for live streams, clips, variants, protected videos and those that do not play here */
private fun toVideoItem(entry: OrfEntry, isInAustria: Boolean): CatalogItem? {
	val isPlayable = entry.videoType == "episode" && entry.isDrmProtected != true

	val isAllowed = isInAustria || entry.allowedCountry != ONLY_AUSTRIA

	if (!isPlayable || !isAllowed || entry.isSignLanguage == true) {
		return null
	}

	return toItem(entry, entry.id, CatalogItemKind.Video)?.copy(durationSeconds = entry.durationSeconds)
}

/** @param show of MediathekViewWeb, @return null for variants and for videos without a page at ORF ON */
fun toSearchResult(show: MediathekShow, isInAustria: Boolean): SearchResult? {
	val id = VIDEO_PAGE.find(show.websiteUrl.orEmpty())?.groupValues?.get(1)
	// the folder of the file tells where it plays
	val isAllowed = isInAustria || "/cms-austria" !in show.videoUrl

	if (id == null || !isAllowed || isVariant(show.title) || "(ÖGS)" in show.title) {
		return null
	}

	return SearchResult(
		item = CatalogItem(
			id = id,
			source = Broadcaster.Orf,
			kind = CatalogItemKind.Video,
			title = show.title,
			subtitle = show.topic.takeIf { it != show.title },
			description = show.description,
			channel = "ORF",
			durationSeconds = show.duration?.toIntOrNull()
		),
		publishedAt = DateTime(show.timestamp * 1000L)
	)
}

/** A film is a series with a single video, which is opened directly. */
private fun toSeriesItem(entry: OrfEntry): CatalogItem? {
	return when {
		entry.isSignLanguageSeries == true -> null
		entry.episodeCount == 1 && entry.newestEpisodeId != null -> {
			toItem(entry, entry.newestEpisodeId, CatalogItemKind.Video)
		}
		else -> toItem(entry, entry.id, CatalogItemKind.Series)
	}
}

private fun toItem(entry: OrfEntry, id: String?, kind: CatalogItemKind): CatalogItem? {
	if (id == null || entry.title == null || isVariant(entry.title)) {
		return null
	}

	return CatalogItem(
		id = id,
		source = Broadcaster.Orf,
		kind = kind,
		title = entry.title,
		description = entry.description,
		channel = "ORF",
		landscapeImageUrl = entry.image?.landscape?.player?.url,
		// without an own poster ORF sends a placeholder
		portraitImageUrl = entry.image?.portrait?.player?.url?.takeIf { "/default_2x3/" !in it }
	)
}

private fun isVariant(title: String): Boolean {
	return isVariantTitle(title) || VARIANT_PREFIXES.any { title.startsWith(it) }
}

package com.yonn2222.zapp.data.library

import com.yonn2222.zapp.data.catalog.Broadcaster
import com.yonn2222.zapp.data.catalog.CatalogItem
import com.yonn2222.zapp.data.catalog.CatalogItemKind

/** @return null if this show does not come from the catalog but from the classic search */
fun MediathekShow.toCatalogItem(): CatalogItem? {
	val sourceKey = apiId.substringBefore(':', missingDelimiterValue = "")
	val source = Broadcaster.entries.find { it.key == sourceKey } ?: return null

	return CatalogItem(
		id = apiId.substringAfter(':'),
		source = source,
		kind = CatalogItemKind.Video,
		title = title,
		subtitle = topic.takeIf { it != title },
		description = description,
		channel = channel,
		landscapeImageUrl = imageUrl,
		durationSeconds = duration?.toIntOrNull(),
		detailsUrl = detailsUrl,
		seriesId = seriesId,
		seasonTitle = seasonTitle,
		episodeNumber = episodeNumber,
		availableUntil = availableUntil,
		minimumAge = minimumAge
	)
}

/** Without addresses, those are loaded before it is played. */
fun CatalogItem.toShow(topic: String) = MediathekShow(
	apiId = libraryId,
	topic = topic,
	title = title,
	description = description,
	channel = channel.orEmpty(),
	duration = durationSeconds?.toString(),
	videoUrl = "",
	imageUrl = landscapeImageUrl,
	detailsUrl = detailsUrl,
	seriesId = seriesId,
	seasonTitle = seasonTitle,
	episodeNumber = episodeNumber,
	availableUntil = availableUntil,
	minimumAge = minimumAge
)

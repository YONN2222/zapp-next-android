package com.yonn2222.zapp.data.backup

import com.yonn2222.zapp.data.catalog.Broadcaster
import com.yonn2222.zapp.data.search.OWN_ROW_PREFIX
import com.yonn2222.zapp.data.search.OwnRow
import com.yonn2222.zapp.data.search.SearchFilter
import com.yonn2222.zapp.data.search.SearchOrder
import com.yonn2222.zapp.data.search.SearchRequest

private const val IOS_ROW_PREFIX = "own_"
private const val ALL_RESULTS = "all"

fun toIosRowKey(key: String): String =
	if (key.startsWith(OWN_ROW_PREFIX)) IOS_ROW_PREFIX + capitalId(key.removePrefix(OWN_ROW_PREFIX)) else key

fun toOwnRowKey(key: String): String =
	if (key.startsWith(IOS_ROW_PREFIX)) OWN_ROW_PREFIX + key.removePrefix(IOS_ROW_PREFIX).lowercase() else key

fun OwnRow.toBackup() = BackupRow(
	id = capitalId(key.removePrefix(OWN_ROW_PREFIX)),
	name = title,
	search = search?.let { search ->
		BackupSearch(
			query = search.query,
			limits = BackupLimits(
				sources = search.filter.broadcasters.sorted(),
				minMinutes = search.filter.minMinutes ?: 0,
				maxMinutes = search.filter.maxMinutes ?: 0,
				onlyWithSubtitles = true.takeIf { search.filter.onlyWithSubtitles }
			),
			order = search.order,
			tab = tab ?: ALL_RESULTS
		)
	},
	collectionId = collectionId?.let(::capitalId)
)

fun BackupRow.toOwnRow() = OwnRow(
	key = OWN_ROW_PREFIX + id,
	title = name,
	search = search?.let { search ->
		val filter = SearchFilter(
			// a row of the classic mode names channels, which the catalog does not know
			broadcasters = search.limits.sources.filter { source -> Broadcaster.entries.any { it.key == source } }.toSet(),
			minMinutes = search.limits.minMinutes.coerceIn(0, MOST_MINUTES).takeIf { it > 0 },
			maxMinutes = search.limits.maxMinutes.coerceIn(0, MOST_MINUTES).takeIf { it > 0 },
			onlyWithSubtitles = search.limits.onlyWithSubtitles == true
		)
		SearchRequest(search.query, filter, search.order ?: SearchOrder.Relevance)
	},
	collectionId = collectionId,
	tab = search?.tab?.takeIf { it != ALL_RESULTS }
)

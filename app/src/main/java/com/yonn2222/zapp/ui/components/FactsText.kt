package com.yonn2222.zapp.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import com.yonn2222.zapp.R
import com.yonn2222.zapp.data.catalog.CatalogItem
import com.yonn2222.zapp.data.catalog.CatalogItemKind

/** The line below a card, never empty. One word like "Film" says too little, so the length or the channel follows. */
@Composable
fun cardFacts(item: CatalogItem): String {
	val subtitle = item.subtitle?.takeIf { it.isNotEmpty() }
	val minutes = item.durationSeconds?.let { it / 60 }?.takeIf { it > 0 }
	val seasonCount = item.seasonCount?.takeIf { it > 0 }
	val length = when {
		seasonCount != null -> pluralStringResource(R.plurals.seasons, seasonCount, seasonCount)
		minutes != null -> stringResource(R.string.minutes, minutes)
		else -> null
	}
	if (subtitle == null && item.kind == CatalogItemKind.Video && length != null) return length

	val text = subtitle ?: when (item.kind) {
		CatalogItemKind.Series -> stringResource(R.string.kind_series)
		CatalogItemKind.Video -> stringResource(R.string.kind_video)
		CatalogItemKind.Live -> ""
	}

	return when {
		' ' in text -> text
		else -> listOf(text, length ?: item.channel ?: item.source.displayName).filter { it.isNotEmpty() }.joinToString(", ")
	}
}

/** Everything known about a title in one line, for example "Doku-Serie, 1 Staffel, BR". */
@Composable
fun factsText(item: CatalogItem, withChannel: Boolean = true): String {
	val minutes = item.durationSeconds?.let { it / 60 }?.takeIf { it > 0 }
	val seasonCount = item.seasonCount?.takeIf { it > 0 }
	val kind = when {
		item.subtitle != null -> item.subtitle
		item.kind == CatalogItemKind.Series -> stringResource(R.string.kind_series)
		minutes == null -> stringResource(R.string.kind_video)
		else -> null
	}

	return listOfNotNull(
		kind,
		seasonCount?.let { pluralStringResource(R.plurals.seasons, it, it) },
		minutes?.let { stringResource(R.string.minutes, it) },
		item.channel.takeIf { withChannel }
	).joinToString(", ")
}

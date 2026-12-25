package com.yonn2222.zapp.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.yonn2222.zapp.data.catalog.CatalogItem
import com.yonn2222.zapp.data.catalog.withoutSeries
import com.yonn2222.zapp.data.settings.CardSize
import com.yonn2222.zapp.ui.television.TelevisionCatalogCard
import com.yonn2222.zapp.ui.television.staysInLine
import com.yonn2222.zapp.ui.theme.KinoColors
import com.yonn2222.zapp.ui.theme.KinoSpacing
import com.yonn2222.zapp.ui.theme.KinoType
import com.yonn2222.zapp.ui.theme.LocalAppearance
import com.yonn2222.zapp.ui.theme.isTelevision

val posterWidth: Dp
	@Composable get() = (if (isTelevision()) 111.dp else 118.dp) * LocalAppearance.current.cardSize.scale

val landscapeWidth: Dp
	@Composable get() = (if (isTelevision()) 202.dp else 210.dp) * LocalAppearance.current.cardSize.scale

/** Cards next to each other only look good if all of them have the same shape. */
fun showsPosters(items: List<CatalogItem>): Boolean = items.all { it.portraitImageUrl != null }

/** Not every source has an own image for landscape cards. */
val CatalogItem.landscapeCover: String?
	get() = landscapeImageUrl ?: portraitImageUrl

/** Poster or landscape image with title. */
@Composable
fun CatalogCard(
	item: CatalogItem,
	isPoster: Boolean,
	onClick: () -> Unit,
	modifier: Modifier = Modifier,
	onLongClick: (() -> Unit)? = null,
	/** Stands in front of the second line, posters get a line for it. */
	note: String? = null
) {
	if (isTelevision()) {
		TelevisionCatalogCard(item, isPoster, note, onClick, modifier, onLongClick)
	} else if (isPoster && note != null) {
		Column(modifier.width(posterWidth)) {
			PosterCard(item, onClick, onLongClick = onLongClick)
			Text(note, Modifier.padding(top = 6.dp), color = KinoColors.TextSecondary, style = KinoType.CardMeta)
		}
	} else if (isPoster) {
		PosterCard(item, onClick, modifier, onLongClick)
	} else {
		LandscapeCard(
			title = item.title.withoutSeries(item.subtitle),
			imageUrl = item.landscapeCover,
			onClick = onClick,
			modifier = modifier,
			subtitle = listOfNotNull(note, cardFacts(item)).joinToString(", "),
			onLongClick = onLongClick
		)
	}
}

/** @return how many cards fit next to each other, phones show 3 posters or 2 landscape cards in the normal size */
@Composable
fun itemsPerLine(isPoster: Boolean): Int {
	val width = LocalWindowInfo.current.containerDpSize.width - KinoSpacing.PageMargin * 2
	val cardWidth = if (isPoster) posterWidth else landscapeWidth
	val fitting = ((width + KinoSpacing.BetweenItems) / (cardWidth + KinoSpacing.BetweenItems)).toInt()
	val minimum = when (LocalAppearance.current.cardSize) {
		CardSize.Small -> if (isPoster) 4 else 2
		CardSize.Normal -> if (isPoster) 3 else 2
		CardSize.Large -> if (isPoster) 2 else 1
	}

	return fitting.coerceAtLeast(minimum)
}

fun LazyListScope.catalogGrid(
	items: List<CatalogItem>,
	isPoster: Boolean,
	itemsPerLine: Int,
	onItemClick: (CatalogItem) -> Unit
) {
	cardGrid(items, key = { it.libraryId }, isPoster, itemsPerLine) { item, modifier ->
		CatalogCard(item, isPoster, onClick = { onItemClick(item) }, modifier)
	}
}

/** Lines of cards that fill the width of the page. */
fun <T> LazyListScope.cardGrid(
	items: List<T>,
	key: (T) -> Any,
	isPoster: Boolean,
	itemsPerLine: Int,
	card: @Composable (T, Modifier) -> Unit
) {
	val lines = items.chunked(itemsPerLine)

	itemsIndexed(lines, key = { _, line -> key(line.first()) }) { index, line ->
		Row(
			modifier = Modifier
				.staysInLine()
				.fillMaxWidth()
				.padding(horizontal = KinoSpacing.PageMargin)
				.padding(top = if (index == 0) 8.dp else if (isPoster) KinoSpacing.BetweenItems else 18.dp),
			horizontalArrangement = Arrangement.spacedBy(KinoSpacing.BetweenItems)
		) {
			line.forEach { item -> card(item, Modifier.weight(1f)) }
			// the last cards are not wider than the others
			repeat(itemsPerLine - line.size) { Spacer(Modifier.weight(1f)) }
		}
	}
}

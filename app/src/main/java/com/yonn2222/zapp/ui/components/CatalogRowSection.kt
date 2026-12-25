package com.yonn2222.zapp.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.focusRestorer
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.yonn2222.zapp.R
import com.yonn2222.zapp.data.catalog.CatalogItem
import com.yonn2222.zapp.data.catalog.HomeFilter
import com.yonn2222.zapp.data.catalog.JoinedRow
import com.yonn2222.zapp.data.settings.EXPIRING_SOON
import com.yonn2222.zapp.ui.television.TelevisionRow
import com.yonn2222.zapp.ui.theme.KinoColors
import com.yonn2222.zapp.ui.theme.KinoShapes
import com.yonn2222.zapp.ui.theme.KinoSpacing
import com.yonn2222.zapp.ui.theme.KinoTheme
import com.yonn2222.zapp.ui.theme.KinoType
import com.yonn2222.zapp.ui.theme.isTelevision
import org.koin.compose.koinInject

/**
 * Heading with a horizontally scrolling list of cards.
 *
 * @param onShowAllClick makes the heading a button, on televisions the last card, null if all items are already visible
 */
@Composable
fun RowSection(
	title: String,
	modifier: Modifier = Modifier,
	onShowAllClick: (() -> Unit)? = null,
	listState: LazyListState = rememberLazyListState(),
	content: LazyListScope.() -> Unit
) {
	var hasFocus by remember { mutableStateOf(false) }

	// new items come before the first one, but the list would stay at the old first one
	SideEffect {
		val isAtStart = listState.firstVisibleItemIndex == 0 && listState.firstVisibleItemScrollOffset == 0
		if (isAtStart && !hasFocus) {
			listState.requestScrollToItem(0)
		}
	}

	if (isTelevision()) {
		TelevisionRow(title, listState, modifier.onFocusChanged { hasFocus = it.hasFocus }, onShowAllClick, content)
		return
	}

	Column(
		modifier
			.onFocusChanged { hasFocus = it.hasFocus }
			.padding(top = KinoSpacing.AboveRow - HEADING_PADDING)
	) {
		RowHeading(title, onShowAllClick)

		LazyRow(
			modifier = Modifier
				.padding(top = 12.dp - HEADING_PADDING)
				// a remote control comes back to the card it has left
				.focusRestorer(),
			state = listState,
			contentPadding = PaddingValues(horizontal = KinoSpacing.PageMargin),
			horizontalArrangement = Arrangement.spacedBy(KinoSpacing.BetweenItems),
			content = content
		)
	}
}

/** Makes the heading large enough for fingers without moving its text. */
private val HEADING_PADDING = 12.dp

@Composable
private fun RowHeading(title: String, onShowAllClick: (() -> Unit)?) {
	val showAll = stringResource(R.string.show_all)
	val clickable = if (onShowAllClick == null) {
		Modifier
	} else {
		Modifier
			.kinoClickable(KinoShapes.Cover, onClick = onShowAllClick)
			.semantics { onClick(label = showAll, action = null) }
	}

	Row(
		modifier = Modifier
			// the cards below would cover the ring around it
			.zIndex(1f)
			.padding(horizontal = KinoSpacing.PageMargin)
			.then(clickable)
			.semantics { heading() }
			.heightIn(min = 48.dp)
			.padding(vertical = HEADING_PADDING),
		verticalAlignment = Alignment.CenterVertically
	) {
		Text(title, Modifier.weight(1f, fill = false), style = KinoType.RowTitle)

		if (onShowAllClick != null) {
			Icon(
				painter = painterResource(R.drawable.lucide_chevron_right),
				contentDescription = null,
				modifier = Modifier
					.padding(start = 4.dp)
					.size(20.dp),
				tint = KinoColors.TextSecondary
			)
		}
	}
}

@Composable
fun CatalogRowSection(
	row: JoinedRow,
	onItemClick: (CatalogItem) -> Unit,
	/** Null for rows that have no page of their own. */
	onShowAllClick: (() -> Unit)?,
	modifier: Modifier = Modifier,
	/** The page behind "show all" has the rest. */
	maximumItems: Int = koinInject<HomeFilter>().rules.maximumTitles
) {
	val items = row.items.take(maximumItems)
	val showsPosters = showsPosters(items)
	val hasHiddenItems = row.hasMoreItems || row.items.size > items.size || items.size > itemsPerLine(showsPosters)
	val listState = rememberLazyListState()

	LoadCoversAhead(listState, items, showsPosters)

	RowSection(rowTitle(row), modifier, onShowAllClick?.takeIf { hasHiddenItems }, listState) {
		items(items, key = { it.libraryId }) { item ->
			val note = if (row.group == EXPIRING_SOON) expiryText(item.availableUntil) else null
			CatalogCard(item, showsPosters, onClick = { onItemClick(item) }, note = note)
		}
	}
}

@Preview
@Composable
private fun CatalogRowSectionPreview() {
	KinoTheme {
		CatalogRowSection(
			row = JoinedRow("crime", "Krimis", List(5) { previewItem.copy(id = "$it") }, parts = emptyList()),
			onItemClick = {},
			onShowAllClick = {}
		)
	}
}

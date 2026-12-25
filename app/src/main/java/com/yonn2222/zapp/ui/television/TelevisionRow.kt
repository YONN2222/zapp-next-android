package com.yonn2222.zapp.ui.television

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.BringIntoViewSpec
import androidx.compose.foundation.gestures.LocalBringIntoViewSpec
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.yonn2222.zapp.R
import com.yonn2222.zapp.ui.components.kinoClickable
import com.yonn2222.zapp.ui.components.landscapeWidth
import com.yonn2222.zapp.ui.theme.KinoColors
import com.yonn2222.zapp.ui.theme.KinoShapes
import com.yonn2222.zapp.ui.theme.KinoSpacing
import com.yonn2222.zapp.ui.theme.KinoType

private val BETWEEN_CARDS = 13.dp
private val BELOW_ROW = 20.dp

/** Heading and one line of a [TelevisionRow] before its cards begin. */
val ROW_HEADING_HEIGHT = 32.dp

/** Row of a page. The focused card stands at the left edge, so the eye does not have to follow it. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun TelevisionRow(
	title: String,
	listState: LazyListState,
	modifier: Modifier = Modifier,
	onShowAllClick: (() -> Unit)? = null,
	content: LazyListScope.() -> Unit
) {
	val margin = KinoSpacing.PageMargin
	val scrolling = rememberAlignedScrolling(margin)

	Column(modifier.padding(bottom = BELOW_ROW)) {
		Text(
			text = title,
			modifier = Modifier
				.height(ROW_HEADING_HEIGHT)
				.padding(horizontal = margin)
				.semantics { heading() },
			style = KinoType.ListTitle,
			maxLines = 1,
			overflow = TextOverflow.Ellipsis
		)

		FocusRow { focusModifier ->
			CompositionLocalProvider(LocalBringIntoViewSpec provides scrolling) {
				LazyRow(
					modifier = focusModifier,
					state = listState,
					contentPadding = PaddingValues(horizontal = margin),
					horizontalArrangement = Arrangement.spacedBy(BETWEEN_CARDS)
				) {
					content()
					onShowAllClick?.let { item(key = "show_all") { ShowAllCard(it) } }
				}
			}
		}
	}
}

@Composable
private fun ShowAllCard(onClick: () -> Unit) {
	Column(
		modifier = Modifier
			.size(landscapeWidth * 9 / 16)
			.kinoClickable(KinoShapes.Cover, onClick = onClick)
			.background(KinoColors.Surface, KinoShapes.Cover),
		verticalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterVertically),
		horizontalAlignment = Alignment.CenterHorizontally
	) {
		Icon(painterResource(R.drawable.lucide_chevron_right), null, Modifier.size(24.dp))
		Text(stringResource(R.string.show_all), style = KinoType.CardTitle, textAlign = TextAlign.Center)
	}
}

/** Scrolls until what has the focus is at this distance from the start of the list. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun rememberAlignedScrolling(distance: Dp): BringIntoViewSpec {
	val pixels = with(LocalDensity.current) { distance.toPx() }

	return remember(pixels) {
		object : BringIntoViewSpec {
			override fun calculateScrollDistance(offset: Float, size: Float, containerSize: Float) = offset - pixels
		}
	}
}

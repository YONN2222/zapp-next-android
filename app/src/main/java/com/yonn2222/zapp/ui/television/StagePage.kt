package com.yonn2222.zapp.ui.television

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.gestures.LocalBringIntoViewSpec
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.yonn2222.zapp.ui.components.LargeTitle
import com.yonn2222.zapp.ui.components.inOneParagraph
import com.yonn2222.zapp.ui.theme.KinoColors
import com.yonn2222.zapp.ui.theme.KinoSpacing
import com.yonn2222.zapp.ui.theme.KinoType

/** The row with the focus always stands here. */
private val ROWS_TOP = 220.dp

/** At the start the rows are lower, so only the first one is visible. */
private val ROWS_OFFSET_AT_START = 162.dp
private val START_TEXT_BOTTOM = 184.dp
private val TEXT_WIDTH = 430.dp
private const val MOVE_DURATION = 300

/** The last line of a page can also stand at the top. */
private val LAST_LINE_HEIGHT = 100.dp

/**
 * Page with a large picture behind it that tells about the focused card, and rows of cards below.
 *
 * @param start what the page begins with, null if it begins with its first row
 * @param buttons for [start], they are the first to get the focus
 * @param aboveFocus height of the part of a row that stands above its cards
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun StagePage(
	start: StageInfo?,
	buttons: @Composable () -> Unit = {},
	listState: LazyListState = rememberLazyListState(),
	aboveFocus: Dp = ROW_HEADING_HEIGHT,
	rows: LazyListScope.() -> Unit
) {
	val stage = remember { Stage() }
	var isInRows by rememberSaveable { mutableStateOf(false) }
	val isAtStart = start != null && !isInRows
	val startShare = animateFloatAsState(if (isAtStart) 1f else 0f, tween(MOVE_DURATION))
	val margin = KinoSpacing.PageMargin
	val rowsHeight = LocalWindowInfo.current.containerDpSize.height - ROWS_TOP

	SideEffect {
		if (isAtStart) stage.shown = start
	}
	LaunchedEffect(isAtStart) {
		// rows that arrive later can come before the first one, the list would stay where it was
		snapshotFlow { listState.firstVisibleItemIndex }
			.collect { if (isAtStart && it > 0) listState.scrollToItem(0) }
	}

	Box(Modifier.fillMaxSize()) {
		StagePicture(stage.shown?.imageUrl, startShare::value)

		if (start != null) {
			Column(
				Modifier
					.align(Alignment.BottomStart)
					.padding(start = margin, bottom = START_TEXT_BOTTOM)
					.graphicsLayer {
						alpha = startShare.value
						// so the way up from the rows leads to it
						translationY = -ROWS_OFFSET_AT_START.toPx() * (1 - startShare.value)
					}
			) {
				StageText(start, KinoType.StageTitle)
				val firstModifier = Modifier.startsFocus()
				FocusRow { focusModifier ->
					Row(
						modifier = firstModifier
							.then(focusModifier)
							.onFocusChanged { if (it.hasFocus) isInRows = false }
							.focusGroup()
							.padding(top = 17.dp),
						horizontalArrangement = Arrangement.spacedBy(11.dp),
						verticalAlignment = Alignment.CenterVertically
					) { buttons() }
				}
			}
		}

		Crossfade(
			targetState = stage.shown.takeIf { !isAtStart },
			modifier = Modifier.padding(start = margin, top = 35.dp)
		) { info ->
			if (info != null) StageText(info, KinoType.WideHeroTitle)
		}

		CompositionLocalProvider(
			LocalStage provides stage,
			LocalBringIntoViewSpec provides rememberAlignedScrolling(aboveFocus)
		) {
			LazyColumn(
				modifier = (if (start == null) Modifier.startsFocus() else Modifier)
					.padding(top = ROWS_TOP)
					.graphicsLayer { translationY = ROWS_OFFSET_AT_START.toPx() * startShare.value }
					.onFocusChanged { if (it.hasFocus) isInRows = true },
				state = listState,
				contentPadding = PaddingValues(bottom = rowsHeight - LAST_LINE_HEIGHT),
				content = rows
			)
		}
	}
}

@Composable
private fun StageText(info: StageInfo, titleStyle: TextStyle) {
	Column(Modifier.width(TEXT_WIDTH)) {
		LargeTitle(info.title, titleStyle, maxLines = 2)
		info.facts?.takeIf { it.isNotEmpty() }?.let {
			Text(
				text = it,
				modifier = Modifier.padding(top = 8.dp),
				style = KinoType.StageFacts,
				maxLines = 1,
				overflow = TextOverflow.Ellipsis
			)
		}
		info.text?.takeIf { it.isNotBlank() }?.let {
			Text(
				text = it.inOneParagraph(),
				modifier = Modifier.padding(top = 4.dp, end = 40.dp),
				color = KinoColors.NavigationInactive,
				style = KinoType.Facts,
				maxLines = 2,
				overflow = TextOverflow.Ellipsis
			)
		}
	}
}

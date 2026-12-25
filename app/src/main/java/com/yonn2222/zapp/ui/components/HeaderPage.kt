package com.yonn2222.zapp.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.PullToRefreshDefaults
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.isTraversalGroup
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.traversalIndex
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.yonn2222.zapp.R
import com.yonn2222.zapp.ui.television.TelevisionHeaderPage
import com.yonn2222.zapp.ui.theme.KinoColors
import com.yonn2222.zapp.ui.theme.KinoSpacing
import com.yonn2222.zapp.ui.theme.KinoType
import com.yonn2222.zapp.ui.theme.isTelevision
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.hazeSource
import dev.chrisbanes.haze.rememberHazeState

private val HEADER_HEIGHT = 56.dp

private val SEARCH_FIELD_HEIGHT = 64.dp

/** Pulling down loads the page again. */
class PageRefresh(val isRunning: Boolean, val onStart: () -> Unit)

/**
 * Scrolling page whose header stays at the top and becomes glass when content is below it. Televisions only show
 * the title and the action.
 *
 * @param refreshPadding height of what lies on the content below the header, the sign for loading comes after it
 * @param action button at the end of the header
 * @param searchField second line of the header
 */
@Composable
fun HeaderPage(
	title: String,
	onBackClick: (() -> Unit)? = null,
	startsBelowHeader: Boolean = true,
	refresh: PageRefresh? = null,
	refreshPadding: Dp = 0.dp,
	listState: LazyListState = rememberLazyListState(),
	action: (@Composable () -> Unit)? = null,
	searchField: (@Composable () -> Unit)? = null,
	content: LazyListScope.() -> Unit
) {
	if (isTelevision()) {
		TelevisionHeaderPage(title, listState, action, searchField, content)
		return
	}

	val pageContent = rememberHazeState()
	val headerHeight = headerSpace() + if (searchField == null) 0.dp else SEARCH_FIELD_HEIGHT

	RefreshableBox(refresh, headerHeight + refreshPadding) {
		FocusArea(headerHeight) {
			LazyColumn(
				modifier = Modifier
					.fillMaxSize()
					.hazeSource(pageContent),
				state = listState,
				contentPadding = PaddingValues(
					top = if (startsBelowHeader) headerHeight else 0.dp,
					bottom = bottomBarSpace()
				),
				content = content
			)
		}

		Box(
			Modifier
				.height(headerHeight)
				// screen readers start with it, although the list lies below it from the top on
				.semantics {
					isTraversalGroup = true
					traversalIndex = -1f
				}
		) {
			HeaderGlass(isVisible = listState.canScrollBackward, behind = pageContent)
			Column {
				PageHeader(title, onBackClick, action)
				searchField?.let {
					Box(
						Modifier
							.padding(horizontal = KinoSpacing.PageMargin)
							.padding(top = 6.dp)
					) { it() }
				}
			}
		}
	}
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun RefreshableBox(refresh: PageRefresh?, topPadding: Dp, content: @Composable BoxScope.() -> Unit) {
	if (refresh == null) {
		Box(Modifier.fillMaxSize(), content = content)
		return
	}

	val state = rememberPullToRefreshState()

	PullToRefreshBox(
		isRefreshing = refresh.isRunning,
		onRefresh = refresh.onStart,
		modifier = Modifier.fillMaxSize(),
		state = state,
		indicator = {
			PullToRefreshDefaults.Indicator(
				state = state,
				isRefreshing = refresh.isRunning,
				modifier = Modifier
					.align(Alignment.TopCenter)
					.padding(top = topPadding),
				containerColor = KinoColors.SelectedChoice,
				color = KinoColors.Text
			)
		},
		content = content
	)
}

@Composable
private fun HeaderGlass(isVisible: Boolean, behind: HazeState) {
	AnimatedVisibility(isVisible, enter = fadeIn(), exit = fadeOut()) {
		// nothing darkens the content below the header, so the glass has to
		GlassSurface(
			behind = behind,
			shape = RectangleShape,
			modifier = Modifier
				.fillMaxSize()
				// keeps touches away from the cards below
				.pointerInput(Unit) {}
		) {
			Spacer(
				Modifier
					.matchParentSize()
					.background(Color.Black.copy(alpha = 0.3f))
			)
		}
	}
}

/** Height of the header including the status bar. */
@Composable
fun headerSpace(): Dp {
	return HEADER_HEIGHT + WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
}

/** Shows the logo if there is no way back. */
@Composable
private fun PageHeader(
	title: String,
	onBackClick: (() -> Unit)?,
	action: (@Composable () -> Unit)?
) {
	Row(
		modifier = Modifier
			.fillMaxWidth()
			.height(headerSpace())
			.statusBarsPadding()
			.padding(horizontal = KinoSpacing.PageMargin),
		horizontalArrangement = Arrangement.spacedBy(12.dp),
		verticalAlignment = Alignment.CenterVertically
	) {
		if (onBackClick == null) {
			Icon(painterResource(R.drawable.ic_zapp_tv), null, Modifier.size(34.dp))
		} else {
			BackButton(onBackClick)
		}

		Text(
			text = title,
			modifier = Modifier
				.weight(1f)
				.semantics { heading() },
			style = KinoType.Header,
			maxLines = 1,
			overflow = TextOverflow.Ellipsis
		)

		action?.invoke()
	}
}

package com.yonn2222.zapp.ui.television

import androidx.activity.compose.BackHandler
import androidx.activity.compose.LocalActivity
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp

private val PAGE_SHIFT = 150.dp
private const val OPEN_DURATION = 220

private val veil = Brush.horizontalGradient(
	0.16f to Color.Black.copy(alpha = 0.96f),
	0.34f to Color.Black.copy(alpha = 0.7f),
	1f to Color.Black.copy(alpha = 0.35f)
)

/** All pages, and the rail beside the main ones. An open rail moves the page to the right and darkens it. */
@Composable
fun TelevisionFrame(
	rail: Rail,
	route: String?,
	isKids: Boolean,
	isClassic: Boolean,
	onPageClick: (RailPage) -> Unit,
	content: @Composable () -> Unit
) {
	val activity = LocalActivity.current
	val currentPage = rail.pageOf(route)
	val opening by animateFloatAsState(if (rail.isOpen) 1f else 0f, tween(OPEN_DURATION))

	Box(
		Modifier
			.fillMaxSize()
			// when the focused card is gone, the system gives the focus to whatever comes first
			.focusProperties { onEnter = { rail.page.requestFocus() } }
			.focusGroup()
	) {
		Box(Modifier.graphicsLayer { translationX = PAGE_SHIFT.toPx() * opening }) {
			CompositionLocalProvider(LocalRail provides rail, content = content)
		}

		if (currentPage != null) {
			Spacer(
				Modifier
					.matchParentSize()
					.graphicsLayer { alpha = opening }
					.background(veil)
			)
			RailBar(rail, railPages(isKids, isClassic), currentPage, onPageClick)

			BackHandler {
				when {
					!rail.isOpen -> rail.open(byBack = true)
					rail.isOpenedByBack -> activity?.finish()
					else -> rail.page.requestFocus()
				}
			}
		}
	}
}

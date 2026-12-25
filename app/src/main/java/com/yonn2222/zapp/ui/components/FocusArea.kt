package com.yonn2222.zapp.ui.components

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.gestures.BringIntoViewSpec
import androidx.compose.foundation.gestures.LocalBringIntoViewSpec
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp

/**
 * Around the list of a page. With a keyboard the list scrolls so far that nothing with the focus is
 * behind the header or the bottom bar.
 *
 * @param top height of what lies above the list
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun FocusArea(top: Dp, list: @Composable () -> Unit) {
	val density = LocalDensity.current
	val covered = with(density) { top.toPx() to bottomBarSpace().toPx() }
	var height by remember { mutableIntStateOf(0) }

	val scrolling = remember(covered) {
		object : BringIntoViewSpec {
			override fun calculateScrollDistance(offset: Float, size: Float, containerSize: Float): Float {
				// the rows inside of the page ask too, nothing covers them at the sides
				if (containerSize.toInt() != height) {
					return super.calculateScrollDistance(offset, size, containerSize)
				}

				val (above, below) = covered
				return super.calculateScrollDistance(offset - above, size, containerSize - above - below)
			}
		}
	}

	Box(
		Modifier
			.fillMaxSize()
			.onSizeChanged { height = it.height }
	) {
		CompositionLocalProvider(LocalBringIntoViewSpec provides scrolling, content = list)
	}
}

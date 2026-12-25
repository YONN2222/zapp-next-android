package com.yonn2222.zapp.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.DragInteraction
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.yonn2222.zapp.R
import com.yonn2222.zapp.data.catalog.CatalogItem
import com.yonn2222.zapp.data.catalog.ChannelTable
import com.yonn2222.zapp.data.catalog.hasTitleInPoster
import com.yonn2222.zapp.ui.components.allowsMovingContent
import com.yonn2222.zapp.ui.theme.KinoColors
import com.yonn2222.zapp.ui.theme.isWideScreen
import dev.chrisbanes.haze.HazeState
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import org.koin.compose.koinInject

private val IMAGE_DURATION = 8.seconds

/**
 * Large images the user can swipe through.
 *
 * @param changesByItself shows the next image after some seconds, until the user swipes. It waits
 * while one of the buttons has the focus of a remote control or keyboard.
 * @param images gets the images, for glass that lies above them
 */
@Composable
fun HeroPager(
	items: List<CatalogItem>,
	savedIds: Set<String>,
	images: HazeState,
	changesByItself: Boolean,
	onItemClick: (CatalogItem) -> Unit,
	onPlayClick: (CatalogItem) -> Unit,
	onSaveClick: (CatalogItem) -> Unit,
	onChooseCollection: (CatalogItem) -> Unit,
	channelTable: ChannelTable = koinInject()
) {
	val pagerState = rememberPagerState { items.size }
	var hasFocus by remember { mutableStateOf(false) }
	var isTouched by rememberSaveable { mutableStateOf(false) }

	LaunchedEffect(pagerState) {
		pagerState.interactionSource.interactions.first { it is DragInteraction.Start }
		isTouched = true
	}

	if (changesByItself && items.size > 1 && !isTouched && !hasFocus && allowsMovingContent()) {
		NextImageEffect(pagerState)
	}

	Column(Modifier.onFocusChanged { hasFocus = it.hasFocus }) {
		HorizontalPager(
			state = pagerState,
			beyondViewportPageCount = 1,
			// keeps the visible title in place when fresh rows arrive
			key = { index -> items[index].libraryId },
			verticalAlignment = Alignment.Top
		) { index ->
			val item = items[index]

			HomeHero(
				item = item,
				hasTitleInPoster = hasTitleInPoster(item, channelTable),
				isSaved = item.libraryId in savedIds,
				images = images,
				onClick = { onItemClick(item) },
				onPlayClick = { onPlayClick(item) },
				onSaveClick = { onSaveClick(item) },
				onChooseCollection = { onChooseCollection(item) }
			)
		}

		if (items.size > 1) {
			PageDots(count = items.size, current = pagerState.currentPage)
		}
	}
}

@Composable
private fun NextImageEffect(pagerState: PagerState) {
	val lifecycleOwner = LocalLifecycleOwner.current

	LaunchedEffect(pagerState) {
		lifecycleOwner.repeatOnLifecycle(Lifecycle.State.RESUMED) {
			while (true) {
				delay(IMAGE_DURATION)
				pagerState.animateScrollToPage((pagerState.currentPage + 1) % pagerState.pageCount)
			}
		}
	}
}

/** Has the height of the image on phones, so the rows do not move much when it arrives. */
@Composable
fun HeroPlaceholder() {
	Spacer(
		Modifier
			.fillMaxWidth()
			.aspectRatio(if (isWideScreen()) 16f / 9f else 3f / 4f)
			.background(Brush.verticalGradient(listOf(KinoColors.Surface, Color.Transparent)))
	)
}

@Composable
private fun PageDots(count: Int, current: Int) {
	val description = stringResource(R.string.page_position, current + 1, count)

	Row(
		modifier = Modifier
			.fillMaxWidth()
			.padding(top = 14.dp)
			.semantics { contentDescription = description },
		horizontalArrangement = Arrangement.spacedBy(7.dp, Alignment.CenterHorizontally)
	) {
		repeat(count) { index ->
			val color = if (index == current) KinoColors.Text else KinoColors.InactiveDot

			Box(
				Modifier
					.size(6.dp)
					.background(color, CircleShape)
			)
		}
	}
}

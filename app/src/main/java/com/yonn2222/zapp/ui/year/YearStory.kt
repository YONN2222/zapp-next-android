package com.yonn2222.zapp.ui.year

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import com.yonn2222.zapp.R
import com.yonn2222.zapp.data.history.YearInReview
import com.yonn2222.zapp.data.history.YearPage
import com.yonn2222.zapp.data.history.pages
import com.yonn2222.zapp.ui.components.GlassButton
import com.yonn2222.zapp.ui.components.GlassIconButton
import com.yonn2222.zapp.ui.components.KinoProgressBar
import com.yonn2222.zapp.ui.components.allowsMovingContent
import com.yonn2222.zapp.ui.television.LocalFocusMemory
import com.yonn2222.zapp.ui.theme.KinoColors
import com.yonn2222.zapp.ui.theme.isTelevision
import kotlinx.coroutines.delay

private const val PAGE_MILLIS = 6_000
private const val STEP_MILLIS = 50

/** So small that stretching it over the screen blurs it, also below Android 12. */
private const val BLURRED_WIDTH = 24

@Composable
fun YearStoryDialog(review: YearInReview, onDismiss: () -> Unit) {
	Dialog(onDismiss, DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
		CompositionLocalProvider(LocalContentColor provides KinoColors.Text, LocalFocusMemory provides null) {
			YearStory(review, onDismiss)
		}
	}
}

/** The pages of one year like stories: tap right or left, hold to pause. */
@Composable
private fun YearStory(review: YearInReview, onDismiss: () -> Unit) {
	val pages = review.pages
	var index by rememberSaveable { mutableIntStateOf(0) }
	val page = pages[index.coerceAtMost(pages.lastIndex)]
	var progress by remember(index) { mutableFloatStateOf(0f) }
	var isHeld by remember { mutableStateOf(false) }

	// not with reduced motion or a screen reader
	val movesByItself = allowsMovingContent()
	val turn = { step: Int -> index = (index + step).coerceIn(0, pages.lastIndex) }

	LaunchedEffect(index, movesByItself) {
		if (!movesByItself) {
			return@LaunchedEffect
		}
		while (progress < 1) {
			delay(STEP_MILLIS.toLong())
			if (!isHeld) {
				progress += STEP_MILLIS.toFloat() / PAGE_MILLIS
			}
		}
		turn(1)
	}

	Box(
		Modifier
			.fillMaxSize()
			.background(Color.Black)
	) {
		Background(review, page)
		// lies below the page, so the buttons of the last one get their taps first
		Box(
			Modifier
				.fillMaxSize()
				.pointerInput(pages.size) {
					detectTapGestures(
						onPress = {
							isHeld = true
							tryAwaitRelease()
							isHeld = false
						},
						// without this a long hold would count as a tap
						onLongPress = {},
						onTap = { position -> turn(if (position.x < size.width / 3) -1 else 1) }
					)
				}
		)

		Column(
			Modifier
				.fillMaxSize()
				.statusBarsPadding()
				.navigationBarsPadding()
				.padding(16.dp),
			horizontalAlignment = Alignment.CenterHorizontally
		) {
			ProgressLines(pages.size, index, if (movesByItself) progress else 1f)
			GlassIconButton(
				icon = R.drawable.lucide_x,
				contentDescription = stringResource(R.string.close),
				onClick = onDismiss,
				modifier = Modifier
					.align(Alignment.End)
					.padding(top = 12.dp)
			)

			AnimatedContent(
				targetState = page,
				modifier = Modifier
					.weight(1f)
					.fillMaxWidth(),
				transitionSpec = {
					fadeIn(tween(500)) + slideInVertically(tween(500)) { it / 30 } togetherWith fadeOut(tween(200))
				},
				contentAlignment = Alignment.Center
			) { shownPage ->
				Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
					if (shownPage == YearPage.Summary) {
						YearSummary(review)
					} else {
						YearPageContent(review, shownPage)
					}
				}
			}

			// a remote control and a screen reader can not tap a side of the screen
			if (!movesByItself || isTelevision()) {
				StepButtons(turn)
			}
		}
	}
}

/** The colour comes from the covers behind strongly frosted glass. */
@Composable
private fun Background(review: YearInReview, page: YearPage) {
	val ofSeries = review.topSeries?.imageUrl ?: review.topShows.firstOrNull()?.imageUrl
	val cover = if (page == YearPage.Shows) review.topShows.firstOrNull()?.imageUrl else ofSeries

	if (cover != null) {
		AsyncImage(
			model = ImageRequest.Builder(LocalContext.current).data(cover).size(BLURRED_WIDTH).build(),
			contentDescription = null,
			modifier = Modifier.fillMaxSize(),
			contentScale = ContentScale.Crop
		)
		Box(
			Modifier
				.fillMaxSize()
				.background(Color.Black.copy(alpha = 0.55f))
		)
	}
}

@Composable
private fun ProgressLines(count: Int, index: Int, progress: Float) {
	Row(
		modifier = Modifier
			.fillMaxWidth()
			.clearAndSetSemantics {},
		horizontalArrangement = Arrangement.spacedBy(4.dp)
	) {
		repeat(count) { line ->
			val filled = when {
				line < index -> 1f
				line == index -> progress
				else -> 0f
			}
			// the dark track of the covers would not show on black
			KinoProgressBar(filled, Modifier.weight(1f), track = Color.White.copy(alpha = 0.25f))
		}
	}
}

@Composable
private fun StepButtons(turn: (Int) -> Unit) {
	val next = remember { FocusRequester() }
	val isTelevision = isTelevision()

	LaunchedEffect(Unit) {
		if (isTelevision) next.requestFocus()
	}

	Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
		GlassButton(stringResource(R.string.year_previous), icon = null, onClick = { turn(-1) })
		GlassButton(
			text = stringResource(R.string.year_next),
			icon = null,
			onClick = { turn(1) },
			modifier = Modifier.focusRequester(next)
		)
	}
}

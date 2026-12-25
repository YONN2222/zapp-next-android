package com.yonn2222.zapp.ui.home

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.yonn2222.zapp.data.catalog.CatalogItem
import com.yonn2222.zapp.ui.components.CatalogImage
import com.yonn2222.zapp.ui.components.LargeTitle
import com.yonn2222.zapp.ui.components.bottomBarSpace
import com.yonn2222.zapp.ui.components.factsText
import com.yonn2222.zapp.ui.components.inOneParagraph
import com.yonn2222.zapp.ui.components.kinoClickable
import com.yonn2222.zapp.ui.components.previewItem
import com.yonn2222.zapp.ui.theme.KinoColors
import com.yonn2222.zapp.ui.theme.KinoSpacing
import com.yonn2222.zapp.ui.theme.KinoTheme
import com.yonn2222.zapp.ui.theme.KinoType
import com.yonn2222.zapp.ui.theme.isWideScreen
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.hazeSource
import dev.chrisbanes.haze.rememberHazeState

/** Below the image, for the texts and buttons that do not fit on it. */
private val SPACE_BELOW_IMAGE = 110.dp

/** Large image of one title at the top of the home page. */
@Composable
fun HomeHero(
	item: CatalogItem,
	hasTitleInPoster: Boolean,
	isSaved: Boolean,
	images: HazeState,
	onClick: () -> Unit,
	onPlayClick: () -> Unit,
	onSaveClick: () -> Unit,
	onChooseCollection: () -> Unit
) {
	if (isWideScreen()) {
		WideHero(item, images, onClick) { HeroButtons(isSaved, onPlayClick, onSaveClick, onChooseCollection) }
	} else {
		PhoneHero(item, hasTitleInPoster, images, onClick) { HeroButtons(isSaved, onPlayClick, onSaveClick, onChooseCollection) }
	}
}

/** Poster over the full width with centred texts below. */
@Composable
private fun PhoneHero(
	item: CatalogItem,
	hasTitleInPoster: Boolean,
	images: HazeState,
	onClick: () -> Unit,
	buttons: @Composable () -> Unit
) {
	val window = LocalWindowInfo.current.containerDpSize
	val posterHeight = window.width * 4 / 3
	// the buttons stay above the bottom bar, also on short screens
	val imageHeight = minOf(posterHeight, window.height - bottomBarSpace() - SPACE_BELOW_IMAGE)
		.coerceAtLeast(300.dp)
	val hasPoster = item.portraitImageUrl != null

	Box(
		Modifier
			.fillMaxWidth()
			.height(imageHeight + SPACE_BELOW_IMAGE)
	) {
		Box(
			Modifier
				.fillMaxSize()
				.hazeSource(images)
		) {
			CatalogImage(
				url = item.portraitImageUrl ?: item.landscapeImageUrl,
				contentDescription = null,
				modifier = Modifier
					.fillMaxWidth()
					.height(imageHeight),
				// short screens cut the poster, the lettering is mostly at its lower end
				alignment = if (hasTitleInPoster) Alignment.BottomCenter else Alignment.TopCenter,
				isMainPicture = true
			)
			HeroShade(imageHeight, clearUntil = if (hasPoster) 0.8f else 0.4f)
		}
		HeroClickArea(item, onClick)

		Column(
			modifier = Modifier
				.align(Alignment.BottomCenter)
				.padding(horizontal = KinoSpacing.PageMargin),
			horizontalAlignment = Alignment.CenterHorizontally
		) {
			if (!hasTitleInPoster) {
				LargeTitle(
					text = item.title,
					style = KinoType.Display,
					modifier = Modifier.clearAndSetSemantics { },
					textAlign = TextAlign.Center,
					maxLines = 3
				)
			}
			Text(
				text = factsText(item),
				modifier = Modifier.padding(top = 6.dp, bottom = 16.dp),
				style = KinoType.Facts,
				textAlign = TextAlign.Center,
				maxLines = 2,
				overflow = TextOverflow.Ellipsis
			)
			buttons()
		}
	}
}

/** Landscape image with the texts at the bottom left. */
@Composable
private fun WideHero(
	item: CatalogItem,
	images: HazeState,
	onClick: () -> Unit,
	buttons: @Composable () -> Unit
) {
	val window = LocalWindowInfo.current.containerDpSize
	val imageHeight = minOf(window.width * 9 / 16, window.height * 0.7f).coerceAtLeast(420.dp)

	Box(
		Modifier
			.fillMaxWidth()
			.height(imageHeight)
	) {
		Box(
			Modifier
				.fillMaxSize()
				.hazeSource(images)
		) {
			CatalogImage(
				url = item.landscapeImageUrl ?: item.portraitImageUrl,
				contentDescription = null,
				modifier = Modifier.fillMaxSize(),
				alignment = Alignment.TopCenter,
				isMainPicture = true
			)
			HeroShade(imageHeight, clearUntil = 0.4f, darkensStart = true)
		}
		HeroClickArea(item, onClick)

		Column(
			Modifier
				.align(Alignment.BottomStart)
				.padding(horizontal = KinoSpacing.PageMargin)
				.widthIn(max = 480.dp)
		) {
			Text(
				text = item.title,
				modifier = Modifier.clearAndSetSemantics { },
				style = KinoType.WideHeroTitle,
				maxLines = 2,
				overflow = TextOverflow.Ellipsis
			)
			Text(
				text = factsText(item),
				modifier = Modifier.padding(top = 6.dp),
				style = KinoType.Facts,
				maxLines = 1,
				overflow = TextOverflow.Ellipsis
			)
			item.description?.let {
				Text(
					text = it.inOneParagraph(),
					modifier = Modifier.padding(top = 6.dp),
					color = KinoColors.TextSecondary,
					style = KinoType.Body,
					maxLines = 2,
					overflow = TextOverflow.Ellipsis
				)
			}
			Box(Modifier.padding(top = 16.dp)) { buttons() }
		}
	}
}

@Composable
private fun HeroClickArea(item: CatalogItem, onClick: () -> Unit) {
	Box(
		Modifier
			.fillMaxSize()
			// the buttons are the targets for keyboard and remote control
			.focusProperties { canFocus = false }
			.kinoClickable(RectangleShape, onClick = onClick)
			.semantics { contentDescription = item.title }
	)
}

@Preview
@Preview(widthDp = 320, fontScale = 1.3f)
@Preview(widthDp = 900)
@Composable
private fun HomeHeroPreview() {
	KinoTheme {
		HomeHero(previewItem, false, false, rememberHazeState(), onClick = {}, onPlayClick = {}, onSaveClick = {}, onChooseCollection = {})
	}
}

package com.yonn2222.zapp.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.yonn2222.zapp.data.catalog.CatalogItem
import com.yonn2222.zapp.data.catalog.ChannelTable
import com.yonn2222.zapp.data.catalog.hasTitleInPoster
import com.yonn2222.zapp.ui.theme.KinoType
import org.koin.compose.koinInject

/** Many pictures are bright or have texts of their own, white text must always be readable on them. */
val textShade = Brush.verticalGradient(
	0f to Color.Transparent,
	0.32f to Color.Black.copy(alpha = 0.78f),
	1f to Color.Black.copy(alpha = 0.92f)
)

/** Portrait image, with the title above it if the picture itself does not show it. */
@Composable
fun PosterImage(item: CatalogItem, modifier: Modifier, channelTable: ChannelTable = koinInject()) {
	Box(modifier, contentAlignment = Alignment.BottomStart) {
		val isTitleInPoster = hasTitleInPoster(item, channelTable)
		CatalogImage(
			url = item.portraitImageUrl,
			contentDescription = item.title,
			modifier = Modifier.fillMaxSize(),
			title = item.title.takeIf { isTitleInPoster }
		)

		if (!isTitleInPoster) {
			TitleOnCover(item.title)
		}
	}
}

/** At the lower edge of a picture, which already has the title as its description. */
@Composable
fun TitleOnCover(title: String, modifier: Modifier = Modifier, spaceBelow: Dp = 0.dp) {
	Text(
		text = title,
		modifier = modifier
			.fillMaxWidth()
			.background(textShade)
			.padding(start = 10.dp, end = 10.dp, top = 28.dp, bottom = 10.dp + spaceBelow)
			.clearAndSetSemantics {},
		style = KinoType.CardTitle,
		maxLines = 3,
		overflow = TextOverflow.Ellipsis
	)
}

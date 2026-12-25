package com.yonn2222.zapp.ui.components

import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.yonn2222.zapp.R
import com.yonn2222.zapp.data.catalog.CatalogItem
import com.yonn2222.zapp.ui.theme.KinoShapes

@Composable
fun PosterCard(
	item: CatalogItem,
	onClick: () -> Unit,
	modifier: Modifier = Modifier,
	onLongClick: (() -> Unit)? = null
) {
	PosterImage(
		item = item,
		modifier = modifier
			.width(posterWidth)
			.aspectRatio(3f / 4f)
			.kinoClickable(
				shape = KinoShapes.Cover,
				longClickLabel = stringResource(R.string.more_actions),
				onLongClick = onLongClick,
				onClick = onClick
			)
			.cover()
	)
}

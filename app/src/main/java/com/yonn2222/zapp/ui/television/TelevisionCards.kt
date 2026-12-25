package com.yonn2222.zapp.ui.television

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.yonn2222.zapp.R
import com.yonn2222.zapp.data.catalog.CatalogItem
import com.yonn2222.zapp.data.catalog.ChannelTable
import com.yonn2222.zapp.data.catalog.hasTitleInCover
import com.yonn2222.zapp.ui.components.CatalogImage
import com.yonn2222.zapp.ui.components.KinoProgressBar
import com.yonn2222.zapp.ui.components.PosterCard
import com.yonn2222.zapp.ui.components.TitleOnCover
import com.yonn2222.zapp.ui.components.cover
import com.yonn2222.zapp.ui.components.kinoClickable
import com.yonn2222.zapp.ui.components.landscapeWidth
import com.yonn2222.zapp.ui.theme.KinoShapes
import com.yonn2222.zapp.ui.theme.LocalAppearance
import org.koin.compose.koinInject

/** Picture without texts below it, the area at the top of the page has them. */
@Composable
fun TelevisionCard(
	info: StageInfo,
	onClick: () -> Unit,
	modifier: Modifier = Modifier,
	progress: Float? = null,
	hasTitleInImage: Boolean = false,
	onLongClick: (() -> Unit)? = null,
	image: @Composable () -> Unit = { CatalogImage(info.imageUrl, null, Modifier.fillMaxSize()) }
) {
	val showsTitle = LocalAppearance.current.showsCardTitles && !hasTitleInImage

	Box(
		modifier
			.width(landscapeWidth)
			.aspectRatio(16f / 9f)
			.showsOnStage(info)
			.kinoClickable(
				shape = KinoShapes.Cover,
				longClickLabel = stringResource(R.string.more_actions),
				onLongClick = onLongClick,
				onClick = onClick
			)
			.semantics { contentDescription = info.title }
			.cover()
	) {
		image()
		if (showsTitle) TitleOnCover(info.title, Modifier.align(Alignment.BottomStart), if (progress == null) 0.dp else 10.dp)
		progress?.let {
			KinoProgressBar(
				progress = it,
				modifier = Modifier
					.align(Alignment.BottomCenter)
					.padding(9.dp)
			)
		}
	}
}

/** Title of the catalog as a poster or as a landscape picture. */
@Composable
fun TelevisionCatalogCard(
	item: CatalogItem,
	isPoster: Boolean,
	note: String?,
	onClick: () -> Unit,
	modifier: Modifier,
	onLongClick: (() -> Unit)?,
	channelTable: ChannelTable = koinInject()
) {
	val info = stageInfo(item, note)

	if (isPoster) {
		PosterCard(item, onClick, modifier.showsOnStage(info), onLongClick)
	} else {
		TelevisionCard(info, onClick, modifier, hasTitleInImage = hasTitleInCover(item, channelTable), onLongClick = onLongClick)
	}
}

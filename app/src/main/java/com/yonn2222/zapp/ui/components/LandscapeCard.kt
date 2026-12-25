package com.yonn2222.zapp.ui.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.yonn2222.zapp.R
import com.yonn2222.zapp.ui.television.StageInfo
import com.yonn2222.zapp.ui.television.TelevisionCard
import com.yonn2222.zapp.ui.theme.KinoColors
import com.yonn2222.zapp.ui.theme.KinoShapes
import com.yonn2222.zapp.ui.theme.KinoTheme
import com.yonn2222.zapp.ui.theme.KinoType
import com.yonn2222.zapp.ui.theme.LocalAppearance
import com.yonn2222.zapp.ui.theme.isTelevision

/** @param progress between 0 and 1, or null to show no progress bar */
@Composable
fun LandscapeCard(
	title: String,
	imageUrl: String?,
	onClick: () -> Unit,
	modifier: Modifier = Modifier,
	subtitle: String? = null,
	progress: Float? = null,
	onLongClick: (() -> Unit)? = null,
	/** Only televisions show it. */
	description: String? = null
) {
	if (isTelevision()) {
		TelevisionCard(StageInfo(title, subtitle, description, imageUrl), onClick, modifier, progress, onLongClick = onLongClick)
		return
	}

	val showsTitle = LocalAppearance.current.showsCardTitles

	Column(
		modifier
			.width(landscapeWidth)
			.kinoClickable(
				shape = KinoShapes.Cover,
				longClickLabel = stringResource(R.string.more_actions),
				onLongClick = onLongClick,
				onClick = onClick
			)
			// screen readers always get the texts
			.then(if (showsTitle) Modifier else Modifier.semantics { contentDescription = listOfNotNull(title, subtitle).joinToString(", ") })
	) {
		LandscapeImage(imageUrl, progress, title = title.takeUnless { showsTitle })

		if (!showsTitle) {
			return@Column
		}

		Text(
			text = title,
			modifier = Modifier.padding(top = 8.dp),
			style = KinoType.CardTitle,
			maxLines = 1,
			overflow = TextOverflow.Ellipsis
		)

		if (subtitle != null) {
			Text(
				text = subtitle,
				color = KinoColors.TextSecondary,
				style = KinoType.CardMeta,
				maxLines = 1,
				overflow = TextOverflow.Ellipsis
			)
		}
	}
}

/** 16:9 image with an optional progress bar, also used for episodes. */
@Composable
fun LandscapeImage(
	imageUrl: String?,
	progress: Float?,
	modifier: Modifier = Modifier,
	title: String? = null,
	isMainPicture: Boolean = false
) {
	Box(
		modifier
			.aspectRatio(16f / 9f)
			.cover()
	) {
		CatalogImage(imageUrl, contentDescription = null, modifier = Modifier.fillMaxSize(), title = title, isMainPicture = isMainPicture)

		if (progress != null) {
			KinoProgressBar(
				progress = progress,
				modifier = Modifier
					.align(Alignment.BottomCenter)
					.padding(8.dp)
			)
		}
	}
}

@Preview
@Composable
private fun LandscapeCardPreview() {
	KinoTheme {
		LandscapeCard(
			title = "Westend Girl",
			imageUrl = null,
			onClick = {},
			modifier = Modifier.padding(16.dp),
			subtitle = "Folge 1, noch 16 Min.",
			progress = 0.62f
		)
	}
}

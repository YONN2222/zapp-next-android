package com.yonn2222.zapp.ui.details

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.yonn2222.zapp.R
import com.yonn2222.zapp.data.catalog.Episode
import com.yonn2222.zapp.data.catalog.withoutSeries
import com.yonn2222.zapp.ui.components.LandscapeImage
import com.yonn2222.zapp.ui.components.expiryText
import com.yonn2222.zapp.ui.components.kinoClickable
import com.yonn2222.zapp.ui.components.previewItem
import com.yonn2222.zapp.ui.theme.KinoColors
import com.yonn2222.zapp.ui.theme.KinoShapes
import com.yonn2222.zapp.ui.theme.KinoSpacing
import com.yonn2222.zapp.ui.theme.KinoTheme
import com.yonn2222.zapp.ui.theme.KinoType

@Composable
fun EpisodeRow(
	episode: Episode,
	/** Already stands at the top of the page. */
	series: String,
	progress: Float?,
	/** Says that it can not be played here. */
	isBlocked: Boolean,
	/** Only given if the episodes of the season come from different broadcasters. */
	channel: String?,
	onClick: () -> Unit,
	downloadButton: @Composable () -> Unit,
	modifier: Modifier = Modifier,
	onLongClick: (() -> Unit)? = null
) {
	val title = listOfNotNull(episode.number?.let { "$it." }, episode.item.title.withoutSeries(series)).joinToString(" ")

	Row(
		modifier = Modifier
			.fillMaxWidth()
			.padding(start = KinoSpacing.PageMargin, end = KinoSpacing.PageMargin, top = 14.dp),
		horizontalArrangement = Arrangement.spacedBy(10.dp),
		verticalAlignment = Alignment.CenterVertically
	) {
		Row(
			modifier = modifier
				.weight(1f)
				.kinoClickable(
					shape = KinoShapes.Cover,
					isEnabled = !isBlocked,
					longClickLabel = stringResource(R.string.more_actions),
					onLongClick = onLongClick,
					onClick = onClick
				),
			horizontalArrangement = Arrangement.spacedBy(14.dp),
			verticalAlignment = Alignment.CenterVertically
		) {
			LandscapeImage(episode.item.landscapeImageUrl, progress, Modifier.width(130.dp))

			Column(Modifier.weight(1f)) {
				Text(title, style = KinoType.Button, maxLines = 2, overflow = TextOverflow.Ellipsis)

				val minutes = episode.item.durationSeconds?.let { stringResource(R.string.minutes, it / 60) }
				val facts = if (isBlocked) {
					stringResource(R.string.geo_blocked)
				} else {
					listOfNotNull(minutes, expiryText(episode.availableUntil), channel).joinToString(", ")
				}

				if (facts.isNotEmpty()) {
					Text(facts, color = KinoColors.TextSecondary, style = KinoType.Meta)
				}
			}
		}

		downloadButton()
	}
}

@Preview
@Composable
private fun EpisodeRowPreview() {
	val episode = Episode(previewItem.copy(durationSeconds = 2580), number = 1, availableUntil = null)

	KinoTheme {
		EpisodeRow(episode, series = "", progress = 0.6f, isBlocked = false, channel = null, onClick = {}, downloadButton = {})
	}
}

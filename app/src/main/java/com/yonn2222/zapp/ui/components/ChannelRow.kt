package com.yonn2222.zapp.ui.components

import androidx.annotation.DrawableRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.yonn2222.zapp.R
import com.yonn2222.zapp.ui.theme.KinoColors
import com.yonn2222.zapp.ui.theme.KinoShapes
import com.yonn2222.zapp.ui.theme.KinoTheme
import com.yonn2222.zapp.ui.theme.KinoType

/**
 * Live channel with its current show.
 *
 * @param showTitle null while there is no programme information, the channel name is shown instead
 * @param endTime formatted end of the current show
 * @param progress of the current show between 0 and 1
 */
@Composable
fun ChannelRow(
	channelName: String,
	@DrawableRes logo: Int,
	showTitle: String?,
	endTime: String?,
	progress: Float?,
	onClick: () -> Unit,
	modifier: Modifier = Modifier,
	onLongClick: (() -> Unit)? = null
) {
	Row(
		modifier = modifier
			.fillMaxWidth()
			.kinoClickable(
				shape = KinoShapes.Cover,
				longClickLabel = stringResource(R.string.show_details),
				onLongClick = onLongClick,
				onClick = onClick
			),
		horizontalArrangement = Arrangement.spacedBy(16.dp),
		verticalAlignment = Alignment.CenterVertically
	) {
		Image(
			painter = painterResource(logo),
			// without a show the name is already the title
			contentDescription = channelName.takeIf { showTitle != null },
			modifier = Modifier
				.size(width = 92.dp, height = 54.dp)
				.background(KinoColors.Surface, KinoShapes.Cover)
				.padding(10.dp)
		)

		Column(Modifier.weight(1f)) {
			Text(
				text = showTitle ?: channelName,
				style = KinoType.ListTitle,
				maxLines = 2,
				overflow = TextOverflow.Ellipsis
			)

			if (endTime != null && progress != null) {
				Text(
					text = stringResource(R.string.until_time, endTime),
					modifier = Modifier.padding(top = 3.dp, bottom = 8.dp),
					color = KinoColors.TextSecondary,
					style = KinoType.Meta
				)
				KinoProgressBar(progress)
			}
		}
	}
}

@Preview
@Composable
private fun ChannelRowPreview() {
	KinoTheme {
		ChannelRow(
			channelName = "Das Erste",
			logo = R.drawable.channel_logo_das_erste,
			showTitle = "Tagesschau",
			endTime = "20:15",
			progress = 0.4f,
			onClick = {},
			modifier = Modifier.padding(18.dp)
		)
	}
}

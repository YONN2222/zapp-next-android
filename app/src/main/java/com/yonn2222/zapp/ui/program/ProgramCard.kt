package com.yonn2222.zapp.ui.program

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.yonn2222.zapp.R
import com.yonn2222.zapp.data.live.channels.ChannelModel
import com.yonn2222.zapp.data.live.program.ProgramShow
import com.yonn2222.zapp.ui.components.LandscapeImage
import com.yonn2222.zapp.ui.components.clearGlass
import com.yonn2222.zapp.ui.components.kinoClickable
import com.yonn2222.zapp.ui.components.landscapeWidth
import com.yonn2222.zapp.ui.live.formatTime
import com.yonn2222.zapp.ui.theme.KinoColors
import com.yonn2222.zapp.ui.theme.KinoShapes
import com.yonn2222.zapp.ui.theme.KinoType
import com.yonn2222.zapp.ui.theme.cardMetaStyle
import org.joda.time.DateTime

fun ProgramShow.isOver(now: DateTime): Boolean = end != null && !end.isAfter(now)

fun ProgramShow.isRunning(now: DateTime): Boolean = start != null && !start.isAfter(now) && !isOver(now)

/** A show with its time. The running one has a progress bar, those that are over are pale. */
@Composable
fun ProgramCard(
	show: ProgramShow,
	channel: ChannelModel,
	now: DateTime,
	hasReminder: Boolean,
	onClick: () -> Unit
) {
	val isRunning = show.isRunning(now)

	Column(
		Modifier
			.width(landscapeWidth)
			.kinoClickable(KinoShapes.Cover, onClick = onClick)
			.alpha(if (show.isOver(now)) 0.45f else 1f)
	) {
		Box {
			LandscapeImage(show.imageUrl, progress = show.progressAt(now).takeIf { isRunning })

			if (show.imageUrl == null) {
				Image(
					painter = painterResource(channel.drawableId),
					contentDescription = null,
					modifier = Modifier
						.align(Alignment.Center)
						.size(width = 80.dp, height = 40.dp)
				)
			}
			if (hasReminder) {
				Icon(
					painter = painterResource(R.drawable.lucide_bell_ring),
					contentDescription = stringResource(R.string.reminder_set),
					modifier = Modifier
						.align(Alignment.TopEnd)
						.padding(8.dp)
						.size(32.dp)
						.clearGlass(KinoShapes.Capsule)
						.padding(7.dp)
				)
			}
		}

		show.start?.let { start ->
			Text(
				text = if (isRunning) {
					stringResource(R.string.program_now, formatTime(start))
				} else {
					formatTime(start)
				},
				modifier = Modifier.padding(top = 8.dp),
				color = if (isRunning) KinoColors.Text else KinoColors.TextSecondary,
				style = cardMetaStyle
			)
		}
		Text(show.title, style = KinoType.CardTitle, maxLines = 2, overflow = TextOverflow.Ellipsis)
	}
}

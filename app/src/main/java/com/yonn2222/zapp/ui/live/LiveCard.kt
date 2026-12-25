package com.yonn2222.zapp.ui.live

import android.text.format.DateFormat
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import com.yonn2222.zapp.R
import com.yonn2222.zapp.data.live.channels.ChannelModel
import com.yonn2222.zapp.ui.components.CatalogImage
import com.yonn2222.zapp.ui.components.GlassIconButton
import com.yonn2222.zapp.ui.components.KinoProgressBar
import com.yonn2222.zapp.ui.components.clearGlass
import com.yonn2222.zapp.ui.components.cover
import com.yonn2222.zapp.ui.components.kinoClickable
import com.yonn2222.zapp.ui.components.textShade
import com.yonn2222.zapp.ui.television.StageInfo
import com.yonn2222.zapp.ui.television.showsOnStage
import com.yonn2222.zapp.ui.theme.KinoColors
import com.yonn2222.zapp.ui.theme.KinoShapes
import com.yonn2222.zapp.ui.theme.KinoType
import com.yonn2222.zapp.ui.theme.cardMetaStyle
import org.joda.time.DateTime

private val largeShape = RoundedCornerShape(24.dp)
private val smallShape = RoundedCornerShape(18.dp)

/**
 * Picture of the running show with the logo of the channel, or the colour of the channel if there
 * is no picture.
 *
 * @param onMoreClick opens the programme of the channel, also by a long press
 */
@Composable
fun LiveCard(
	liveChannel: LiveChannel,
	onClick: () -> Unit,
	onMoreClick: (() -> Unit)?,
	modifier: Modifier = Modifier,
	isLarge: Boolean = false
) {
	val shape = if (isLarge) largeShape else smallShape
	val channel = liveChannel.channel
	val imageUrl = liveChannel.program?.current?.imageUrl

	Box(
		modifier
			.showsOnStage(stageInfo(liveChannel))
			.kinoClickable(
				shape = shape,
				longClickLabel = stringResource(R.string.show_details),
				onLongClick = onMoreClick,
				onClick = onClick
			)
			.cover(shape)
	) {
		if (imageUrl == null) {
			ChannelBackground(channel, isLarge)
		} else {
			CatalogImage(imageUrl, contentDescription = null, modifier = Modifier.fillMaxSize())
		}

		if (imageUrl != null) {
			GlassLogo(channel, isLarge)
		}
		if (isLarge) {
			LargeCardCorner(onMoreClick)
		}

		CardText(liveChannel, isLarge, Modifier.align(Alignment.BottomStart))
	}
}

@Composable
private fun ChannelBackground(channel: ChannelModel, isLarge: Boolean) {
	Box(
		modifier = Modifier
			.fillMaxSize()
			.background(lerp(Color(channel.color), Color.Black, 0.3f)),
		contentAlignment = Alignment.TopCenter
	) {
		// at the top, where no title can reach it
		Image(
			painter = painterResource(channel.drawableId),
			contentDescription = channel.name,
			modifier = Modifier
				.padding(horizontal = 24.dp)
				.padding(top = if (isLarge) 34.dp else 13.dp)
				.height(if (isLarge) 62.dp else 26.dp)
		)
	}
}

@Composable
private fun GlassLogo(channel: ChannelModel, isLarge: Boolean) {
	Image(
		painter = painterResource(channel.drawableId),
		contentDescription = channel.name,
		modifier = Modifier
			.padding(if (isLarge) 14.dp else 9.dp)
			.size(if (isLarge) DpSize(68.dp, 38.dp) else DpSize(50.dp, 28.dp))
			.clearGlass(KinoShapes.Capsule)
			.padding(if (isLarge) PaddingValues(13.dp, 8.dp) else PaddingValues(9.dp, 6.dp))
	)
}

/** Marks the stream as live and offers what the small cards only have after a long press. */
@Composable
private fun BoxScope.LargeCardCorner(onMoreClick: (() -> Unit)?) {
	Row(
		modifier = Modifier
			.align(Alignment.TopEnd)
			.padding(10.dp),
		horizontalArrangement = Arrangement.spacedBy(8.dp),
		verticalAlignment = Alignment.CenterVertically
	) {
		Row(
			modifier = Modifier
				.height(38.dp)
				.clearGlass(KinoShapes.Capsule)
				.padding(horizontal = 14.dp),
			horizontalArrangement = Arrangement.spacedBy(7.dp),
			verticalAlignment = Alignment.CenterVertically
		) {
			Spacer(
				Modifier
					.size(8.dp)
					.background(KinoColors.Signal, KinoShapes.Capsule)
			)
			Text(stringResource(R.string.nav_live), style = KinoType.CardTitle)
		}

		onMoreClick?.let {
			GlassIconButton(R.drawable.lucide_ellipsis, stringResource(R.string.show_details), it)
		}
	}
}

@Composable
private fun CardText(liveChannel: LiveChannel, isLarge: Boolean, modifier: Modifier) {
	val show = liveChannel.program?.current

	Column(
		modifier
			.fillMaxWidth()
			.background(textShade)
			.padding(horizontal = if (isLarge) 18.dp else 12.dp)
			.padding(top = 26.dp, bottom = if (isLarge) 16.dp else 11.dp),
		Arrangement.spacedBy(2.dp)
	) {
		Text(
			text = show?.title ?: liveChannel.channel.name,
			// the logo already says the name of the channel
			modifier = if (show == null) Modifier.clearAndSetSemantics {} else Modifier,
			style = if (isLarge) KinoType.LiveTitle else KinoType.CardTitle,
			maxLines = if (isLarge) 1 else 2,
			overflow = TextOverflow.Ellipsis
		)

		val facts = if (isLarge) remainingTime(liveChannel) else show?.end?.let { untilTime(it) }
		if (facts != null) {
			Text(
				text = facts,
				color = KinoColors.NavigationInactive,
				style = if (isLarge) KinoType.Meta else cardMetaStyle,
				maxLines = 1,
				overflow = TextOverflow.Ellipsis
			)
		}

		show?.progressAt(liveChannel.now)?.let { KinoProgressBar(it, Modifier.padding(top = 5.dp)) }
	}
}

/** What televisions show about the focused channel. */
@Composable
fun stageInfo(liveChannel: LiveChannel): StageInfo {
	val show = liveChannel.program?.current
	val channelName = liveChannel.channel.name

	return StageInfo(
		title = show?.title ?: channelName,
		facts = listOfNotNull(
			show?.remainingMinutes(liveChannel.now)?.let { stringResource(R.string.remaining_minutes, it) },
			channelName
		).joinToString(", "),
		text = show?.description,
		imageUrl = show?.imageUrl
	)
}

/** For example "Noch 65 Min., danach Tagesschau". */
@Composable
private fun remainingTime(liveChannel: LiveChannel): String? {
	val program = liveChannel.program
	val minutes = program?.current?.remainingMinutes(liveChannel.now) ?: return null
	val remaining = stringResource(R.string.remaining_minutes, minutes)
	val nextTitle = program.next.firstOrNull()?.title ?: return remaining

	return stringResource(R.string.live_then, remaining, nextTitle)
}

@Composable
private fun untilTime(end: DateTime): String = stringResource(R.string.until_time, formatTime(end))

@Composable
fun formatTime(time: DateTime): String {
	return time.toString(if (DateFormat.is24HourFormat(LocalContext.current)) "HH:mm" else "h:mm a")
}

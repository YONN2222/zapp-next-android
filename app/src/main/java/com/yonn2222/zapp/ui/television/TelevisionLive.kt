package com.yonn2222.zapp.ui.television

import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.yonn2222.zapp.data.live.channels.ChannelModel
import com.yonn2222.zapp.ui.live.ChannelListRow
import com.yonn2222.zapp.ui.live.LiveCard
import com.yonn2222.zapp.ui.live.LiveChannel
import com.yonn2222.zapp.ui.live.liveGridLayout
import com.yonn2222.zapp.ui.theme.KinoSpacing

private const val CARDS_PER_LINE = 4
private val BETWEEN_CARDS = 13.dp

/** What of the line above stays visible when a line has the focus. */
private val ABOVE_LINE = 10.dp

/**
 * Channels as a grid, or as a list if the user wants that.
 *
 * @param actions what can be done with the page, above the first channel
 */
@Composable
fun TelevisionLive(
	channels: List<LiveChannel>?,
	isList: Boolean,
	onChannelClick: (ChannelModel) -> Unit,
	onMoreClick: (ChannelModel) -> Unit,
	actions: @Composable () -> Unit,
	emptyText: @Composable () -> Unit
) {
	if (channels == null) {
		return
	}

	StagePage(
		start = null,
		// the page begins with the channels, the actions are above them
		listState = rememberLazyListState(initialFirstVisibleItemIndex = if (channels.isEmpty()) 0 else 1),
		aboveFocus = ABOVE_LINE
	) {
		item(key = "actions") {
			FocusRow { focusModifier ->
				Row(
					modifier = focusModifier
						.focusGroup()
						.padding(start = KinoSpacing.PageMargin, bottom = BETWEEN_CARDS),
					horizontalArrangement = Arrangement.spacedBy(8.dp),
					verticalAlignment = Alignment.CenterVertically
				) { actions() }
			}
		}

		when {
			channels.isEmpty() -> item { emptyText() }
			isList -> items(channels, key = { it.channel.id }) { channel ->
				ChannelListRow(channel, { onChannelClick(channel.channel) }, { onMoreClick(channel.channel) })
			}
			else -> items(channels.chunked(CARDS_PER_LINE), key = { it.first().channel.id }) { line ->
				ChannelLine(line, onChannelClick, onMoreClick)
			}
		}
	}
}

@Composable
private fun ChannelLine(
	channels: List<LiveChannel>,
	onChannelClick: (ChannelModel) -> Unit,
	onMoreClick: (ChannelModel) -> Unit
) {
	val cardHeight = liveGridLayout().cardHeight

	Row(
		modifier = Modifier
			.staysInLine()
			.padding(start = KinoSpacing.PageMargin, end = 48.dp, bottom = BETWEEN_CARDS),
		horizontalArrangement = Arrangement.spacedBy(BETWEEN_CARDS)
	) {
		channels.forEach { channel ->
			LiveCard(
				liveChannel = channel,
				onClick = { onChannelClick(channel.channel) },
				onMoreClick = { onMoreClick(channel.channel) },
				modifier = Modifier
					.weight(1f)
					.height(cardHeight)
			)
		}
		// the last cards are not wider than the others
		repeat(CARDS_PER_LINE - channels.size) { Spacer(Modifier.weight(1f)) }
	}
}

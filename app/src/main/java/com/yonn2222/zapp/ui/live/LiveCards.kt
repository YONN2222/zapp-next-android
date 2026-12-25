package com.yonn2222.zapp.ui.live

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.yonn2222.zapp.R
import com.yonn2222.zapp.data.live.channels.ChannelModel
import com.yonn2222.zapp.ui.components.RowSection
import com.yonn2222.zapp.ui.components.landscapeWidth
import com.yonn2222.zapp.ui.theme.KinoSpacing
import com.yonn2222.zapp.ui.theme.isWideScreen
import org.koin.androidx.compose.koinViewModel

/** Beside the large card fit two lines with two cards. */
private const val CARDS_BESIDE_LARGE_CARD = 4

/** @param cardHeight grows with the font size of the system, because the texts lie on the card */
data class LiveGridLayout(val isWide: Boolean, val cardsPerLine: Int, val largeHeight: Dp, val cardHeight: Dp)

@Composable
fun liveGridLayout(): LiveGridLayout {
	val isWide = isWideScreen()
	val cardHeight = 122.dp * LocalDensity.current.fontScale.coerceAtLeast(1f)

	return LiveGridLayout(
		isWide = isWide,
		cardsPerLine = when {
			!isWide -> 2
			LocalWindowInfo.current.containerDpSize.width < 900.dp -> 3
			else -> 4
		},
		largeHeight = if (isWide) cardHeight * 2 + KinoSpacing.BetweenItems else 214.dp,
		cardHeight = cardHeight
	)
}

/** The first channel as a large card, on wide screens with four others beside it, and a grid below. */
fun LazyListScope.liveCards(
	channels: List<LiveChannel>,
	layout: LiveGridLayout,
	onChannelClick: (ChannelModel) -> Unit,
	onMoreClick: (ChannelModel) -> Unit
) {
	val card = @Composable { channel: LiveChannel, isLarge: Boolean, modifier: Modifier ->
		LiveCard(
			liveChannel = channel,
			onClick = { onChannelClick(channel.channel) },
			onMoreClick = { onMoreClick(channel.channel) },
			modifier = modifier.height(if (isLarge) layout.largeHeight else layout.cardHeight),
			isLarge = isLarge
		)
	}
	val besideLargeCard = if (layout.isWide) channels.drop(1).take(CARDS_BESIDE_LARGE_CARD) else emptyList()

	item(key = "large") {
		CardLine {
			card(channels.first(), true, Modifier.weight(1f))

			if (besideLargeCard.isNotEmpty()) {
				Column(Modifier.weight(1f), Arrangement.spacedBy(KinoSpacing.BetweenItems)) {
					besideLargeCard.chunked(2).forEach { line -> CardsOfLine(line, cardsPerLine = 2, card) }
				}
			}
		}
	}

	val gridLines = channels.drop(1 + besideLargeCard.size).chunked(layout.cardsPerLine)

	items(gridLines, key = { it.first().channel.id }) { line ->
		CardLine { CardsOfLine(line, layout.cardsPerLine, card) }
	}
}

@Composable
private fun CardLine(cards: @Composable RowScope.() -> Unit) {
	Row(
		modifier = Modifier
			.fillMaxWidth()
			.padding(horizontal = KinoSpacing.PageMargin)
			.padding(bottom = KinoSpacing.BetweenItems),
		horizontalArrangement = Arrangement.spacedBy(KinoSpacing.BetweenItems),
		content = cards
	)
}

@Composable
private fun CardsOfLine(
	channels: List<LiveChannel>,
	cardsPerLine: Int,
	card: @Composable (channel: LiveChannel, isLarge: Boolean, modifier: Modifier) -> Unit
) {
	Row(horizontalArrangement = Arrangement.spacedBy(KinoSpacing.BetweenItems)) {
		channels.forEach { card(it, false, Modifier.weight(1f)) }
		// the last cards are not wider than the others
		repeat(cardsPerLine - channels.size) { Spacer(Modifier.weight(1f)) }
	}
}

/** Row of home with all channels of the user. */
@Composable
fun LiveNowRow(onShowAllClick: (() -> Unit)?) {
	val viewModel: LiveViewModel = koinViewModel()
	val channels by viewModel.allChannels.collectAsStateWithLifecycle()
	val play = playChannel()
	val cardHeight = liveGridLayout().cardHeight

	UpdatePrograms(viewModel)

	// "show all" alone would get the focus of a remote control, and the row would stay there
	RowSection(stringResource(R.string.live_now), onShowAllClick = onShowAllClick.takeIf { channels != null }) {
		items(channels.orEmpty(), key = { it.channel.id }) { channel ->
			LiveCard(
				liveChannel = channel,
				onClick = { play(channel.channel) },
				onMoreClick = null,
				modifier = Modifier
					.width(landscapeWidth)
					.height(cardHeight)
			)
		}
	}
}

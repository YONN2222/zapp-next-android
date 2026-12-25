package com.yonn2222.zapp.player.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.yonn2222.zapp.R
import com.yonn2222.zapp.data.catalog.withoutSeries
import com.yonn2222.zapp.player.NextEpisodeState
import com.yonn2222.zapp.player.PlayerError
import com.yonn2222.zapp.ui.components.GlassButton
import com.yonn2222.zapp.ui.components.LandscapeImage
import com.yonn2222.zapp.ui.components.PrimaryButton
import com.yonn2222.zapp.ui.components.clearGlass
import com.yonn2222.zapp.ui.components.playbackErrorText
import com.yonn2222.zapp.ui.theme.KinoColors
import com.yonn2222.zapp.ui.theme.KinoShapes
import com.yonn2222.zapp.ui.theme.KinoType

/** Also the size the picture is loaded in before the card shows. */
val NEXT_CARD_PICTURE = 128.dp

/** Counts down to the next episode during the last seconds or tells why it can not be played. */
@Composable
fun NextEpisodeCard(
	state: NextEpisodeState,
	series: String?,
	onPlayClick: () -> Unit,
	onCancelClick: () -> Unit,
	modifier: Modifier
) {
	val focusRequester = remember { FocusRequester() }

	val spokenText = stringResource(R.string.next_episode)

	LaunchedEffect(Unit) { focusRequester.requestFocus() }

	Column(
		modifier = modifier
			.clearOfSystemBars()
			.padding(20.dp)
			.widthIn(max = 380.dp)
			.clearGlass(KinoShapes.Panel)
			.padding(16.dp),
		verticalArrangement = Arrangement.spacedBy(14.dp)
	) {
		Row(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
			LandscapeImage(state.item.landscapeImageUrl, progress = null, Modifier.width(NEXT_CARD_PICTURE))

			Column(Modifier.weight(1f)) {
				Text(
					text = when {
						state.error != null -> playbackErrorText(state.error)
						else -> stringResource(R.string.next_episode_in, state.secondsLeft ?: 0)
					},
					modifier = Modifier.semantics {
						liveRegion = LiveRegionMode.Polite
						// a screen reader must not read every second
						if (state.error == null) contentDescription = spokenText
					},
					color = KinoColors.TextSecondary,
					style = KinoType.CardMeta
				)
				Text(
					text = listOfNotNull(state.item.episodeNumber?.let { "$it." }, state.item.title.withoutSeries(series)).joinToString(" "),
					style = KinoType.ListTitle,
					maxLines = 2,
					overflow = TextOverflow.Ellipsis
				)
			}
		}
		Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
			PrimaryButton(
				text = stringResource(if (state.error == null) R.string.play_now else R.string.try_again),
				icon = null,
				onClick = onPlayClick,
				modifier = Modifier
					.weight(1f)
					.focusRequester(focusRequester)
			)
			GlassButton(
				text = stringResource(if (state.error == null) R.string.watch_credits else R.string.cancel),
				icon = null,
				onClick = onCancelClick,
				modifier = Modifier.weight(1f)
			)
		}
	}
}

/** Takes the place of the buttons in the middle when the video can not be played. */
@Composable
fun PlayerErrorCard(error: PlayerError, onRetryClick: () -> Unit, modifier: Modifier) {
	val focusRequester = remember { FocusRequester() }

	LaunchedEffect(Unit) { focusRequester.requestFocus() }

	Column(
		modifier = modifier
			.padding(24.dp)
			.widthIn(max = 480.dp)
			.clearGlass(KinoShapes.Panel)
			.padding(20.dp),
		verticalArrangement = Arrangement.spacedBy(14.dp),
		horizontalAlignment = Alignment.CenterHorizontally
	) {
		Text(
			text = stringResource(error.text, error.name),
			modifier = Modifier.semantics { liveRegion = LiveRegionMode.Assertive },
			style = KinoType.Body,
			textAlign = TextAlign.Center
		)
		PrimaryButton(
			text = stringResource(R.string.try_again),
			icon = null,
			onClick = onRetryClick,
			modifier = Modifier.focusRequester(focusRequester)
		)
	}
}

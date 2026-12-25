package com.yonn2222.zapp.player.ui

import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.yonn2222.zapp.R
import com.yonn2222.zapp.player.PlayerError
import com.yonn2222.zapp.ui.components.GlassButton
import com.yonn2222.zapp.ui.components.GlassIconButton
import com.yonn2222.zapp.ui.theme.KinoColors
import com.yonn2222.zapp.ui.theme.KinoType

private val SKIP_SIZE = 54.dp
private val PLAY_SIZE = 72.dp

private val shade = Brush.verticalGradient(
	0f to Color.Black.copy(alpha = 0.6f),
	0.34f to Color.Transparent,
	0.55f to Color.Transparent,
	1f to Color.Black.copy(alpha = 0.67f)
)

enum class PlayerAction {
	Close, PictureInPicture, ShowCasting, ShowMore, PlayOrPause, SkipBack, SkipForward, PreviousChannel, NextChannel,
	ShowLanguages, ShowSleepTimer, PlayNextEpisode, GoToLiveEdge, Retry
}

/**
 * What the controls show besides the state of the playback.
 *
 * @param television name of the device that plays, null while this one does
 * @param timeUntilSleep null while the sleep timer is off
 * @param error why the video can not be played
 */
data class ControlsContent(
	val title: String,
	val subtitle: String?,
	val television: String?,
	val canCast: Boolean,
	val isLive: Boolean,
	val skipSeconds: Int,
	val hasPictureInPicture: Boolean,
	val hasPreviousChannel: Boolean,
	val hasNextChannel: Boolean,
	val hasLanguages: Boolean,
	val hasNextEpisode: Boolean,
	val timeUntilSleep: String?,
	val error: PlayerError?
)

/** Everything above the video: title, buttons and timeline on glass. */
@Composable
fun PlayerControls(
	content: ControlsContent,
	playback: PlaybackState,
	onAction: (PlayerAction) -> Unit,
	onSeek: (Long) -> Unit
) {
	Box(
		Modifier
			.fillMaxSize()
			.background(shade)
	) {
		// in the middle of the video, the bars are not there
		CenterRow(content, playback, onAction, Modifier.align(Alignment.Center))
		OuterControls(content, playback, onAction, onSeek)
	}
}

@Composable
private fun OuterControls(
	content: ControlsContent,
	playback: PlaybackState,
	onAction: (PlayerAction) -> Unit,
	onSeek: (Long) -> Unit
) {
	Box(
		Modifier
			.fillMaxSize()
			.clearOfSystemBars()
			.padding(horizontal = 20.dp, vertical = 16.dp)
	) {
		TopRow(content, onAction)
		Column(
			modifier = Modifier.align(Alignment.BottomEnd),
			verticalArrangement = Arrangement.spacedBy(12.dp),
			horizontalAlignment = Alignment.End
		) {
			Capsules(content, onAction)
			if (content.isLive) {
				LiveMarker(playback.isAtLiveEdge, onClick = { onAction(PlayerAction.GoToLiveEdge) })
			} else {
				PlayerTimeline(
					playback = playback,
					onSeek = onSeek,
					onSkip = { onAction(if (it) PlayerAction.SkipForward else PlayerAction.SkipBack) }
				)
			}
		}
	}
}

@Composable
private fun TopRow(content: ControlsContent, onAction: (PlayerAction) -> Unit) {
	Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
		GlassIconButton(
			R.drawable.lucide_x,
			stringResource(R.string.player_close),
			onClick = { onAction(PlayerAction.Close) }
		)
		Column(
			Modifier
				.weight(1f)
				.padding(horizontal = 4.dp)
				.semantics(mergeDescendants = true) {}
		) {
			Text(content.title, style = KinoType.ListTitle, maxLines = 1, overflow = TextOverflow.Ellipsis)
			val television = content.television?.let { stringResource(R.string.cast_playing_on, it) }
			(television ?: content.subtitle)?.let {
				Text(
					text = it,
					color = KinoColors.TextSecondary,
					style = KinoType.CardMeta,
					maxLines = 1,
					overflow = TextOverflow.Ellipsis
				)
			}
		}
		if (content.canCast) {
			GlassIconButton(
				R.drawable.lucide_cast,
				stringResource(R.string.player_cast),
				onClick = { onAction(PlayerAction.ShowCasting) }
			)
		}
		GlassIconButton(
			R.drawable.lucide_ellipsis,
			stringResource(R.string.player_more),
			onClick = { onAction(PlayerAction.ShowMore) }
		)
		if (content.hasPictureInPicture) {
			GlassIconButton(
				R.drawable.lucide_picture_in_picture_2,
				stringResource(R.string.player_picture_in_picture),
				onClick = { onAction(PlayerAction.PictureInPicture) }
			)
		}
	}
}

@Composable
private fun CenterRow(
	content: ControlsContent,
	playback: PlaybackState,
	onAction: (PlayerAction) -> Unit,
	modifier: Modifier
) {
	Row(
		modifier = modifier,
		horizontalArrangement = Arrangement.spacedBy(28.dp),
		verticalAlignment = Alignment.CenterVertically
	) {
		if (content.isLive) {
			ChannelButton(
				isShown = content.hasPreviousChannel,
				icon = R.drawable.lucide_chevron_left,
				description = stringResource(R.string.player_previous_channel),
				onClick = { onAction(PlayerAction.PreviousChannel) }
			)
		} else if (content.error == null) {
			SkipButton(content.skipSeconds, isForward = false, onClick = { onAction(PlayerAction.SkipBack) })
		}

		if (content.error == null) {
			PlayButton(playback, onClick = { onAction(PlayerAction.PlayOrPause) })
		} else {
			PlayerErrorCard(content.error, { onAction(PlayerAction.Retry) }, Modifier.weight(1f, fill = false))
		}

		if (content.isLive) {
			ChannelButton(
				isShown = content.hasNextChannel,
				icon = R.drawable.lucide_chevron_right,
				description = stringResource(R.string.player_next_channel),
				onClick = { onAction(PlayerAction.NextChannel) }
			)
		} else if (content.error == null) {
			SkipButton(content.skipSeconds, isForward = true, onClick = { onAction(PlayerAction.SkipForward) })
		}
	}
}

/** Gets the focus when the controls appear. */
@Composable
private fun PlayButton(playback: PlaybackState, onClick: () -> Unit) {
	val focusRequester = remember { FocusRequester() }

	LaunchedEffect(Unit) { focusRequester.requestFocus() }

	Box(contentAlignment = Alignment.Center) {
		GlassIconButton(
			icon = if (playback.isPlaying) R.drawable.lucide_pause else R.drawable.lucide_play,
			contentDescription = stringResource(if (playback.isPlaying) R.string.player_pause else R.string.play),
			onClick = onClick,
			modifier = Modifier.focusRequester(focusRequester),
			size = PLAY_SIZE,
			iconSize = 32.dp
		)
		if (playback.isLoading) {
			CircularProgressIndicator(Modifier.size(PLAY_SIZE), color = KinoColors.Text, strokeWidth = 3.dp)
		}
	}
}

@Composable
private fun SkipButton(seconds: Int, isForward: Boolean, onClick: () -> Unit) {
	Box(contentAlignment = Alignment.Center) {
		GlassIconButton(
			icon = if (isForward) R.drawable.lucide_rotate_cw else R.drawable.lucide_rotate_ccw,
			contentDescription = pluralStringResource(
				if (isForward) R.plurals.player_skip_forward else R.plurals.player_skip_back, seconds, seconds
			),
			onClick = onClick,
			size = SKIP_SIZE,
			iconSize = 34.dp
		)
		Text(seconds.toString(), Modifier.clearAndSetSemantics {}, style = KinoType.SkipLength)
	}
}

/** Keeps its place at the first and last channel, so the play button stays in the middle. */
@Composable
private fun ChannelButton(isShown: Boolean, @DrawableRes icon: Int, description: String, onClick: () -> Unit) {
	if (isShown) {
		GlassIconButton(icon, description, onClick, size = SKIP_SIZE, iconSize = 26.dp)
	} else {
		Spacer(Modifier.size(SKIP_SIZE))
	}
}

@Composable
private fun Capsules(content: ControlsContent, onAction: (PlayerAction) -> Unit) {
	FlowRow(
		modifier = Modifier.fillMaxWidth(),
		horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
		verticalArrangement = Arrangement.spacedBy(8.dp)
	) {
		if (content.hasLanguages) {
			GlassButton(
				text = stringResource(R.string.player_language_button),
				icon = R.drawable.lucide_languages,
				onClick = { onAction(PlayerAction.ShowLanguages) }
			)
		}
		GlassButton(
			text = content.timeUntilSleep ?: stringResource(R.string.player_timer_button),
			icon = R.drawable.lucide_timer,
			onClick = { onAction(PlayerAction.ShowSleepTimer) }
		)
		if (content.hasNextEpisode) {
			GlassButton(
				text = stringResource(R.string.next_episode),
				icon = R.drawable.lucide_skip_forward,
				onClick = { onAction(PlayerAction.PlayNextEpisode) }
			)
		}
	}
}

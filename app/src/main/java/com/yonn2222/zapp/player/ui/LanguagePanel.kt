package com.yonn2222.zapp.player.ui

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.yonn2222.zapp.R
import com.yonn2222.zapp.player.LanguageOptions
import com.yonn2222.zapp.player.TrackOption
import com.yonn2222.zapp.ui.components.panel.GlassPanel
import com.yonn2222.zapp.ui.components.panel.PanelChoice
import com.yonn2222.zapp.ui.components.panel.PanelText
import com.yonn2222.zapp.ui.theme.KinoColors
import com.yonn2222.zapp.ui.theme.KinoType
import com.yonn2222.zapp.ui.theme.isWideScreen

/** Every choice works at once and leaves the panel open. */
@Composable
fun LanguagePanel(options: LanguageOptions, onDismiss: () -> Unit) {
	GlassPanel(stringResource(R.string.player_languages), onDismiss) {
		if (options.hasChoice) {
			if (isWideScreen()) {
				Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
					AudioColumn(options.audio, Modifier.weight(1f))
					SubtitleColumn(options.subtitles, Modifier.weight(1f))
				}
			} else {
				AudioColumn(options.audio, Modifier)
				SubtitleColumn(options.subtitles, Modifier.padding(top = 12.dp))
			}
		}
		if (options.isLoading) {
			LoadingLine(stringResource(R.string.loading))
		} else if (!options.hasChoice) {
			PanelText(stringResource(R.string.player_languages_none), Modifier.padding(bottom = 8.dp))
		}
	}
}

@Composable
fun LoadingLine(text: String) {
	Row(
		modifier = Modifier.padding(12.dp),
		horizontalArrangement = Arrangement.spacedBy(4.dp),
		verticalAlignment = Alignment.CenterVertically
	) {
		CircularProgressIndicator(Modifier.size(20.dp), color = KinoColors.Text, strokeWidth = 2.dp)
		PanelText(text)
	}
}

@Composable
private fun AudioColumn(options: List<TrackOption>, modifier: Modifier) {
	OptionColumn(R.string.player_languages_audio, options, R.string.player_languages_no_audio, modifier)
}

@Composable
private fun SubtitleColumn(options: List<TrackOption>, modifier: Modifier) {
	OptionColumn(R.string.player_languages_subtitles, options, R.string.player_languages_no_subtitles, modifier)
}

@Composable
private fun OptionColumn(
	@StringRes title: Int,
	options: List<TrackOption>,
	@StringRes emptyText: Int,
	modifier: Modifier
) {
	Column(modifier, verticalArrangement = Arrangement.spacedBy(4.dp)) {
		Text(
			text = stringResource(title),
			modifier = Modifier
				.padding(horizontal = 16.dp, vertical = 4.dp)
				.semantics { heading() },
			color = KinoColors.TextSecondary,
			style = KinoType.Meta
		)
		options.forEach { option ->
			key(option.label) {
				PanelChoice(
					text = option.label.substringBefore(" ("),
					isSelected = option.isSelected,
					onClick = option.select,
					// "Deutsch (Audiodeskription)" gets two lines
					detail = option.label.substringAfter(" (", "").removeSuffix(")").ifEmpty { null }
				)
			}
		}
		if (options.isEmpty()) {
			PanelText(stringResource(emptyText), Modifier.padding(horizontal = 4.dp))
		}
	}
}

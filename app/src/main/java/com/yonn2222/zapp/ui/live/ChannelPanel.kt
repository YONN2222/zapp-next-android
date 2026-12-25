package com.yonn2222.zapp.ui.live

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.yonn2222.zapp.R
import com.yonn2222.zapp.data.live.channels.ChannelModel
import com.yonn2222.zapp.data.live.program.ProgramShow
import com.yonn2222.zapp.ui.components.panel.GlassPanel
import com.yonn2222.zapp.ui.components.panel.PanelAction
import com.yonn2222.zapp.ui.components.panel.PanelChoice
import com.yonn2222.zapp.ui.components.panel.PanelText
import com.yonn2222.zapp.ui.components.panel.readableWithKeys
import com.yonn2222.zapp.ui.theme.KinoColors
import com.yonn2222.zapp.ui.theme.KinoType

/** What is on now and next, and everything that can be done with a channel. */
@Composable
fun ChannelPanel(
	liveChannel: LiveChannel,
	viewModel: LiveViewModel,
	onRegionClick: (ChannelModel) -> Unit,
	onDismiss: () -> Unit
) {
	val channel = liveChannel.channel
	val favoriteIds by viewModel.favoriteIds.collectAsStateWithLifecycle()
	val isFavorite = channel.id in favoriteIds
	val variants = viewModel.variantsOf(channel)

	GlassPanel(channel.name, onDismiss) {
		liveChannel.program?.current?.let { CurrentShow(it) }

		PanelAction(
			text = stringResource(if (isFavorite) R.string.remove_favorite else R.string.add_favorite),
			icon = if (isFavorite) R.drawable.lucide_star_off else R.drawable.lucide_star,
			onClick = { viewModel.toggleFavorite(channel) }
		)

		liveChannel.program?.next?.takeIf { it.isNotEmpty() }?.let { shows ->
			PanelHeading(stringResource(R.string.live_next))
			shows.forEach { NextShow(it) }
		}

		if (variants.size > 1) {
			PanelHeading(stringResource(R.string.live_region))
			variants.forEach { variant ->
				PanelChoice(variant.name, isSelected = variant == channel, onClick = { onRegionClick(variant) })
			}
		}
	}
}

@Composable
private fun CurrentShow(show: ProgramShow) {
	Column(
		modifier = Modifier.padding(bottom = 8.dp),
		verticalArrangement = Arrangement.spacedBy(4.dp)
	) {
		Text(show.title, Modifier.padding(horizontal = 12.dp), style = KinoType.ListTitle)
		if (show.start != null && show.end != null) {
			PanelText(stringResource(R.string.view_program_info_show_time, formatTime(show.start), formatTime(show.end)))
		}
		show.description?.let { PanelText(it) }
	}
}

@Composable
private fun NextShow(show: ProgramShow) {
	Row(
		modifier = Modifier
			.fillMaxWidth()
			.readableWithKeys()
			.padding(horizontal = 12.dp, vertical = 6.dp)
			.semantics(mergeDescendants = true) {},
		horizontalArrangement = Arrangement.spacedBy(12.dp)
	) {
		show.start?.let {
			Text(
				text = formatTime(it),
				modifier = Modifier.widthIn(min = 48.dp),
				color = KinoColors.TextSecondary,
				style = KinoType.Body
			)
		}
		Text(show.title, style = KinoType.Body)
	}
}

@Composable
private fun PanelHeading(text: String) {
	Text(
		text = text,
		modifier = Modifier
			.padding(start = 12.dp, top = 12.dp, bottom = 4.dp)
			.semantics { heading() },
		style = KinoType.Button
	)
}

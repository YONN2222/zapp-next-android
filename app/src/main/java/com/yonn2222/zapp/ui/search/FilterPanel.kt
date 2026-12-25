package com.yonn2222.zapp.ui.search

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.yonn2222.zapp.R
import com.yonn2222.zapp.data.catalog.Broadcaster
import com.yonn2222.zapp.data.catalog.ChannelFilter
import com.yonn2222.zapp.data.search.SearchFilter
import com.yonn2222.zapp.ui.components.GlassChip
import com.yonn2222.zapp.ui.components.panel.GlassPanel
import com.yonn2222.zapp.ui.components.panel.PanelAction
import com.yonn2222.zapp.ui.components.panel.PanelText
import com.yonn2222.zapp.ui.theme.KinoColors
import com.yonn2222.zapp.ui.theme.KinoType
import org.koin.compose.koinInject

private val lengths = listOf(5, 10, 20, 30, 60, 90, 120)

/** Every choice works at once. A second tap takes it back. */
@Composable
fun FilterPanel(
	filter: SearchFilter,
	broadcasters: Map<String, String>,
	onChange: (SearchFilter) -> Unit,
	onDismiss: () -> Unit,
	title: String = stringResource(R.string.filter),
	hint: String? = null,
	channelFilter: ChannelFilter = koinInject()
) {
	// one that was chosen before it was switched off can still be taken back
	val offeredBroadcasters = broadcasters.filterKeys { it in filter.broadcasters || channelFilter.offers(it) }

	GlassPanel(title, onDismiss) {
		ChipGroup(stringResource(R.string.filter_broadcasters)) {
			offeredBroadcasters.forEach { (key, name) ->
				val isSelected = key in filter.broadcasters
				val newKeys = if (isSelected) filter.broadcasters - key else filter.broadcasters + key
				GlassChip(name, onClick = { onChange(filter.copy(broadcasters = newKeys)) }, isSelected = isSelected)
			}
		}
		LengthChoice(stringResource(R.string.filter_min), filter.minMinutes) { onChange(filter.copy(minMinutes = it)) }
		LengthChoice(stringResource(R.string.filter_max), filter.maxMinutes) { onChange(filter.copy(maxMinutes = it)) }
		ChipGroup(stringResource(R.string.filter_subtitles)) {
			GlassChip(
				text = stringResource(R.string.filter_with_subtitles),
				onClick = { onChange(filter.copy(onlyWithSubtitles = !filter.onlyWithSubtitles)) },
				isSelected = filter.onlyWithSubtitles
			)
		}
		hint?.let { PanelText(it, Modifier.padding(vertical = 8.dp)) }
		PanelAction(
			text = stringResource(R.string.reset),
			icon = R.drawable.lucide_rotate_ccw,
			onClick = { onChange(SearchFilter()) }
		)
	}
}

/** @param key as in a [SearchFilter], so it means a whole Mediathek or a channel of the classic mode */
private fun ChannelFilter.offers(key: String): Boolean {
	val broadcaster = Broadcaster.entries.find { it.key == key }
	return if (broadcaster == null) showsChannel(key) else broadcaster in broadcasters
}

@Composable
private fun LengthChoice(title: String, selected: Int?, onChange: (Int?) -> Unit) {
	ChipGroup(title) {
		lengths.forEach { minutes ->
			GlassChip(
				text = stringResource(R.string.minutes, minutes),
				onClick = { onChange(minutes.takeIf { it != selected }) },
				isSelected = minutes == selected
			)
		}
	}
}

@Composable
private fun ChipGroup(title: String, chips: @Composable () -> Unit) {
	Text(
		text = title,
		modifier = Modifier
			.padding(start = 12.dp, top = 8.dp)
			.semantics { heading() },
		color = KinoColors.TextSecondary,
		style = KinoType.Meta
	)
	FlowRow(Modifier.padding(horizontal = 8.dp), Arrangement.spacedBy(8.dp)) { chips() }
}

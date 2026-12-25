package com.yonn2222.zapp.ui.details

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.yonn2222.zapp.R
import com.yonn2222.zapp.data.catalog.Broadcaster
import com.yonn2222.zapp.data.catalog.ChannelTable
import com.yonn2222.zapp.ui.components.channelLogos
import com.yonn2222.zapp.ui.components.kinoClickable
import com.yonn2222.zapp.ui.components.panel.GlassPanel
import com.yonn2222.zapp.ui.components.panel.PanelChoice
import com.yonn2222.zapp.ui.theme.KinoColors
import com.yonn2222.zapp.ui.theme.KinoShapes
import com.yonn2222.zapp.ui.theme.KinoType
import java.text.DateFormat

/** Says where a series or film comes from. With several broadcasters it opens the choice. */
@Composable
fun SourceLine(state: DetailsState, channelTable: ChannelTable, onChoose: (Broadcaster) -> Unit) {
	var isOpen by rememberSaveable { mutableStateOf(false) }
	val channels = state.offers.mapNotNull { it.channel }.distinctBy(channelTable::nameOf)
	val canChoose = state.offers.size > 1

	if (channels.isEmpty()) {
		return
	}

	Row(
		modifier = if (canChoose) {
			Modifier
				.padding(top = 4.dp)
				.kinoClickable(KinoShapes.Capsule) { isOpen = true }
				.heightIn(min = 44.dp)
		} else {
			Modifier.padding(top = 8.dp)
		},
		horizontalArrangement = Arrangement.spacedBy(8.dp),
		verticalAlignment = Alignment.CenterVertically
	) {
		channels.forEach { name ->
			channelLogos[channelTable.findByName(name)?.channel]?.let {
				// the names follow as text
				Image(painterResource(it), null, Modifier.size(width = 34.dp, height = 18.dp))
			}
		}
		Text(
			text = channels.joinToString(", ", transform = channelTable::nameOf),
			color = KinoColors.TextSecondary,
			style = KinoType.Meta
		)
		if (canChoose) {
			Icon(painterResource(R.drawable.lucide_chevron_down), stringResource(R.string.source_choice), Modifier.size(18.dp))
		}
	}

	if (isOpen) {
		GlassPanel(stringResource(R.string.source_choice), onDismiss = { isOpen = false }) {
			state.offers.forEach { offer ->
				PanelChoice(
					text = stringResource(
						R.string.mediathek_name,
						channelTable.mediatheken.find { it.key == offer.source.key }?.name ?: offer.source.name
					),
					detail = offerFacts(state, offer.source),
					isSelected = offer.source == state.playingSource,
					onClick = {
						isOpen = false
						onChoose(offer.source)
					}
				)
			}
		}
	}
}

/** For example "6 Folgen, bis 11.12.2027", of the episodes that are loaded. */
@Composable
private fun offerFacts(state: DetailsState, source: Broadcaster): String? {
	val episodes = state.seasons.flatMap { it.episodes }.flatMap { it.offers }.filter { it.item.source == source }
	if (episodes.isEmpty()) {
		return null
	}

	val count = pluralStringResource(R.plurals.episodes_count, episodes.size, episodes.size)
	val end = episodes.mapNotNull { it.availableUntil }.minByOrNull { it.millis }
		?: return count
	val date = DateFormat.getDateInstance(DateFormat.MEDIUM).format(end.toDate())

	return "$count, ${stringResource(R.string.available_until, date)}"
}

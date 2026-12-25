package com.yonn2222.zapp.ui.details

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.yonn2222.zapp.R
import com.yonn2222.zapp.ui.components.clearGlass
import com.yonn2222.zapp.ui.components.kinoClickable
import com.yonn2222.zapp.ui.components.panel.GlassPanel
import com.yonn2222.zapp.ui.components.panel.PanelChoice
import com.yonn2222.zapp.ui.theme.KinoShapes
import com.yonn2222.zapp.ui.theme.KinoSpacing
import com.yonn2222.zapp.ui.theme.KinoType

/** Shows the current season and lets the user pick another one, if there is more than one. */
@Composable
fun SeasonPicker(seasons: List<String>, selected: String, onSeasonPick: (String) -> Unit) {
	var isOpen by rememberSaveable { mutableStateOf(false) }

	Box(Modifier.padding(horizontal = KinoSpacing.PageMargin)) {
		if (seasons.size == 1) {
			Text(stringResource(R.string.episodes), style = KinoType.RowTitle)
		} else {
			Row(
				modifier = Modifier
					.kinoClickable(KinoShapes.Capsule) { isOpen = true }
					.clearGlass(KinoShapes.Capsule)
					.heightIn(min = 48.dp)
					.padding(horizontal = 18.dp),
				horizontalArrangement = Arrangement.spacedBy(8.dp),
				verticalAlignment = Alignment.CenterVertically
			) {
				Text(selected, style = KinoType.Button)
				Icon(painterResource(R.drawable.lucide_chevron_down), null, Modifier.size(22.dp))
			}
		}
	}

	if (isOpen) {
		GlassPanel(stringResource(R.string.choose_season), onDismiss = { isOpen = false }) {
			seasons.forEach { season ->
				PanelChoice(
					text = season,
					isSelected = season == selected,
					onClick = {
						isOpen = false
						onSeasonPick(season)
					}
				)
			}
		}
	}
}

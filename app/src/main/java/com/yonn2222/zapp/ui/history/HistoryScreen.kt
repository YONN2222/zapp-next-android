package com.yonn2222.zapp.ui.history

import android.text.format.DateUtils
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.yonn2222.zapp.R
import com.yonn2222.zapp.data.catalog.withoutSeries
import com.yonn2222.zapp.data.history.HistoryEntry
import com.yonn2222.zapp.data.library.MediathekShow
import com.yonn2222.zapp.ui.components.HeaderPage
import com.yonn2222.zapp.ui.components.LandscapeImage
import com.yonn2222.zapp.ui.components.kinoClickable
import com.yonn2222.zapp.ui.components.panel.GlassPanel
import com.yonn2222.zapp.ui.components.panel.ItemAction
import com.yonn2222.zapp.ui.components.panel.PanelActions
import com.yonn2222.zapp.ui.components.panel.accessibilityActions
import com.yonn2222.zapp.ui.live.formatTime
import com.yonn2222.zapp.ui.settings.SettingsHeading
import com.yonn2222.zapp.ui.theme.KinoColors
import com.yonn2222.zapp.ui.theme.KinoShapes
import com.yonn2222.zapp.ui.theme.KinoSpacing
import com.yonn2222.zapp.ui.theme.KinoType
import org.joda.time.LocalDate
import org.koin.androidx.compose.koinViewModel

/** Everything that was watched, by day. A tap plays it again, a long press offers to remove it. */
@Composable
fun HistoryScreen(onPlayClick: (MediathekShow) -> Unit, onBackClick: () -> Unit) {
	val viewModel: HistoryViewModel = koinViewModel()
	val days by viewModel.days.collectAsStateWithLifecycle()
	var openId by rememberSaveable { mutableStateOf<String?>(null) }

	val actions = { entry: HistoryEntry ->
		listOf(
			ItemAction(R.string.remove_from_history, R.drawable.lucide_trash_2, isDestructive = true) {
				viewModel.remove(entry)
			}
		)
	}

	HeaderPage(stringResource(R.string.history), onBackClick) {
		if (days?.isEmpty() == true) {
			item { NothingWatched() }
		}

		days?.forEach { (day, entries) ->
			item(key = day.toString()) { SettingsHeading(dayText(day)) }
			items(entries, key = { it.id }) { entry ->
				HistoryRow(
					entry = entry,
					onClick = { onPlayClick(entry.show) },
					onLongClick = { openId = entry.id },
					modifier = Modifier.accessibilityActions(actions(entry))
				)
			}
		}
	}

	days?.values?.flatten()?.find { it.id == openId }?.let { entry ->
		GlassPanel(entry.title, onDismiss = { openId = null }) {
			PanelActions(actions(entry), onDone = { openId = null })
		}
	}
}

@Composable
private fun HistoryRow(
	entry: HistoryEntry,
	onClick: () -> Unit,
	onLongClick: () -> Unit,
	modifier: Modifier
) {
	val details = listOfNotNull(formatTime(entry.start), entry.seriesTitle, entry.channel).joinToString(", ")

	Row(
		modifier = Modifier
			.padding(horizontal = KinoSpacing.PageMargin)
			.padding(bottom = 14.dp)
			.fillMaxWidth()
			.kinoClickable(
				shape = KinoShapes.Cover,
				longClickLabel = stringResource(R.string.remove_from_history),
				onLongClick = onLongClick,
				onClick = onClick
			)
			.then(modifier),
		horizontalArrangement = Arrangement.spacedBy(14.dp),
		verticalAlignment = Alignment.CenterVertically
	) {
		LandscapeImage(entry.imageUrl, entry.share.toFloat(), Modifier.width(130.dp))
		Column(Modifier.weight(1f)) {
			Text(entry.title.withoutSeries(entry.seriesTitle), style = KinoType.Button, maxLines = 2, overflow = TextOverflow.Ellipsis)
			Text(
				text = details,
				color = KinoColors.TextSecondary,
				style = KinoType.Meta,
				maxLines = 2,
				overflow = TextOverflow.Ellipsis
			)
		}
	}
}

/** Also for the page "Statistik". */
@Composable
fun NothingWatched() {
	Text(
		text = stringResource(R.string.history_empty),
		modifier = Modifier
			.fillMaxWidth()
			.padding(horizontal = 32.dp)
			.padding(top = 48.dp),
		color = KinoColors.TextSecondary,
		style = KinoType.Facts,
		textAlign = TextAlign.Center
	)
}

/** For example "Heute", "Gestern" or "12. Dezember". */
private fun dayText(day: LocalDate): String {
	return DateUtils.getRelativeTimeSpanString(
		day.toDateTimeAtStartOfDay().millis,
		LocalDate.now().toDateTimeAtStartOfDay().millis,
		DateUtils.DAY_IN_MILLIS
	).toString()
}

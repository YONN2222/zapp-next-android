package com.yonn2222.zapp.ui.history

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.yonn2222.zapp.R
import com.yonn2222.zapp.data.history.WatchStatistics
import com.yonn2222.zapp.data.history.WatchTotal
import com.yonn2222.zapp.ui.components.HeaderPage
import com.yonn2222.zapp.ui.components.KinoProgressBar
import com.yonn2222.zapp.ui.components.clearGlass
import com.yonn2222.zapp.ui.settings.SettingsHeading
import com.yonn2222.zapp.ui.television.focusStop
import com.yonn2222.zapp.ui.theme.KinoColors
import com.yonn2222.zapp.ui.theme.KinoShapes
import com.yonn2222.zapp.ui.theme.KinoSpacing
import com.yonn2222.zapp.ui.theme.KinoType
import com.yonn2222.zapp.ui.year.YearSection
import org.koin.androidx.compose.koinViewModel

/** How much the active profile has watched, only from the history on this device. */
@Composable
fun StatisticsScreen(onBackClick: () -> Unit) {
	val viewModel: HistoryViewModel = koinViewModel()
	val statistics by viewModel.statistics.collectAsStateWithLifecycle()
	val years by viewModel.years.collectAsStateWithLifecycle()

	HeaderPage(stringResource(R.string.statistics), onBackClick) {
		val numbers = statistics ?: return@HeaderPage

		if (numbers.topChannels.isEmpty()) {
			item { NothingWatched() }
		} else {
			item {
				WatchedTimes(numbers)
				years?.let { YearSection(it) }
				TotalList(R.string.most_watched_series, numbers.topSeries)
				TotalList(R.string.most_watched_channels, numbers.topChannels)
			}
		}
	}
}

@Composable
private fun WatchedTimes(statistics: WatchStatistics) {
	val context = LocalContext.current

	Column(
		modifier = Modifier
			.padding(horizontal = KinoSpacing.PageMargin, vertical = 12.dp)
			.focusStop(),
		verticalArrangement = Arrangement.spacedBy(10.dp)
	) {
		Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
			NumberTile(R.string.this_week, watchedTime(context, statistics.secondsThisWeek), Modifier.weight(1f))
			NumberTile(R.string.this_month, watchedTime(context, statistics.secondsThisMonth), Modifier.weight(1f))
		}
		Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
			NumberTile(R.string.this_year, watchedTime(context, statistics.secondsThisYear), Modifier.weight(1f))
			NumberTile(R.string.finished_videos, statistics.finishedCount.toString(), Modifier.weight(1f))
		}
	}
}

@Composable
private fun NumberTile(@StringRes title: Int, number: String, modifier: Modifier) {
	Column(
		modifier
			.clearGlass(KinoShapes.Panel)
			.padding(16.dp)
			.semantics(mergeDescendants = true) {}
	) {
		Text(stringResource(title), color = KinoColors.TextSecondary, style = KinoType.Meta)
		Text(number, style = KinoType.Header)
	}
}

/** The bars compare everything with the first one. */
@Composable
private fun TotalList(@StringRes title: Int, totals: List<WatchTotal>) {
	val context = LocalContext.current
	val mostSeconds = totals.firstOrNull()?.seconds ?: return

	SettingsHeading(stringResource(title))
	Column(
		modifier = Modifier.padding(horizontal = KinoSpacing.PageMargin),
		verticalArrangement = Arrangement.spacedBy(16.dp)
	) {
		totals.forEach { total ->
			Column(
				modifier = Modifier
					.focusStop()
					.semantics(mergeDescendants = true) {},
				verticalArrangement = Arrangement.spacedBy(8.dp)
			) {
				Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
					Text(
						text = total.title,
						modifier = Modifier.weight(1f),
						style = KinoType.Button,
						maxLines = 1,
						overflow = TextOverflow.Ellipsis
					)
					Text(watchedTime(context, total.seconds), color = KinoColors.TextSecondary, style = KinoType.Meta)
				}
				KinoProgressBar(total.seconds / mostSeconds.coerceAtLeast(1).toFloat(), Modifier.clearAndSetSemantics {})
			}
		}
	}
}


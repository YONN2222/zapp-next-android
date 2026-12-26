package com.yonn2222.zapp.ui.program

import android.text.format.DateUtils
import androidx.compose.foundation.Image
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.yonn2222.zapp.R
import com.yonn2222.zapp.data.live.channels.ChannelModel
import com.yonn2222.zapp.data.live.program.ProgramShow
import com.yonn2222.zapp.data.reminders.ReminderRepository
import com.yonn2222.zapp.data.reminders.reminderId
import com.yonn2222.zapp.ui.components.GlassChip
import com.yonn2222.zapp.ui.components.GlassIconButton
import com.yonn2222.zapp.ui.components.HeaderPage
import com.yonn2222.zapp.ui.components.kinoClickable
import com.yonn2222.zapp.ui.components.pageStatus
import com.yonn2222.zapp.ui.live.playChannel
import com.yonn2222.zapp.ui.television.FocusRow
import com.yonn2222.zapp.ui.theme.KinoShapes
import com.yonn2222.zapp.ui.theme.KinoSpacing
import com.yonn2222.zapp.ui.theme.KinoType
import com.yonn2222.zapp.ui.theme.isTelevision
import kotlin.time.Duration.Companion.minutes
import kotlinx.coroutines.delay
import org.joda.time.DateTime
import org.joda.time.LocalDate
import org.koin.androidx.compose.koinViewModel
import org.koin.compose.koinInject

const val PROGRAM_ROUTE = "program"

private val UPDATE_INTERVAL = 1.minutes

private data class ChannelShow(val channel: ChannelModel, val show: ProgramShow)

/** Leads to the programme, for the header of the live page. */
@Composable
fun ProgramButton(onClick: () -> Unit) {
	GlassIconButton(R.drawable.lucide_calendar_clock, stringResource(R.string.program), onClick)
}

/** What all channels show on one day of the week, one row per channel. */
@Composable
fun ProgramScreen(
	onBackClick: () -> Unit,
	viewModel: ProgramViewModel = koinViewModel(),
	reminderRepository: ReminderRepository = koinInject()
) {
	val state by viewModel.state.collectAsStateWithLifecycle()
	val days by viewModel.days.collectAsStateWithLifecycle()
	val reminders by reminderRepository.reminders.collectAsState()
	val reminderIds = remember(reminders) { reminders.map { it.id }.toSet() }
	val now = currentTime()
	var openShow by remember { mutableStateOf<ChannelShow?>(null) }

	LifecycleResumeEffect(viewModel) {
		viewModel.updateDays()
		onPauseOrDispose {}
	}

	HeaderPage(stringResource(R.string.program), onBackClick) {
		item { DayChips(days, state.day, onDayClick = viewModel::show) }

		if (state.channels.isEmpty()) {
			pageStatus(state.isLoading, onRetryClick = { viewModel.show(state.day) })
		}
		items(state.channels, key = { "${state.day} ${it.channel.id}" }) { channelDay ->
			ChannelDayRow(channelDay, now, reminderIds, onShowClick = { openShow = ChannelShow(channelDay.channel, it) })
		}
	}

	openShow?.let { (channel, show) ->
		ProgramShowPanel(channel, show, now, onDismiss = { openShow = null })
	}
}

@Composable
private fun DayChips(days: List<LocalDate>, selectedDay: LocalDate, onDayClick: (LocalDate) -> Unit) {
	Row(
		modifier = Modifier
			.horizontalScroll(rememberScrollState())
			.padding(horizontal = KinoSpacing.PageMargin),
		horizontalArrangement = Arrangement.spacedBy(8.dp)
	) {
		days.forEachIndexed { index, day ->
			GlassChip(
				text = when (index) {
					0 -> stringResource(R.string.today)
					1 -> stringResource(R.string.tomorrow)
					else -> formatDate(day.toDateTimeAtStartOfDay())
				},
				onClick = { onDayClick(day) },
				isSelected = day == selectedDay
			)
		}
	}
}

/** Starts with what is on now, everything before is a swipe away. */
@Composable
private fun ChannelDayRow(
	channelDay: ChannelDay,
	now: DateTime,
	reminderIds: Set<String>,
	onShowClick: (ProgramShow) -> Unit
) {
	val channel = channelDay.channel
	val play = playChannel()
	val firstShow = remember(channelDay) { channelDay.shows.indexOfFirst { !it.isOver(now) }.coerceAtLeast(0) }

	Column(Modifier.padding(top = KinoSpacing.AboveRow)) {
		Row(
			modifier = Modifier
				.padding(horizontal = KinoSpacing.PageMargin)
				.semantics(mergeDescendants = true) { heading() }
				// On televisions it would be one more stop between the rows
				.kinoClickable(KinoShapes.Key, isEnabled = !isTelevision()) { play(channel) },
			horizontalArrangement = Arrangement.spacedBy(12.dp),
			verticalAlignment = Alignment.CenterVertically
		) {
			Image(painterResource(channel.drawableId), null, Modifier.size(width = 44.dp, height = 24.dp))
			Text(channel.name, style = KinoType.RowTitle)
		}
		FocusRow { focusModifier ->
			LazyRow(
				modifier = focusModifier.padding(top = 12.dp),
				state = rememberLazyListState(initialFirstVisibleItemIndex = firstShow),
				contentPadding = PaddingValues(horizontal = KinoSpacing.PageMargin),
				horizontalArrangement = Arrangement.spacedBy(KinoSpacing.BetweenItems)
			) {
				items(channelDay.shows) { show ->
					ProgramCard(
						show = show,
						channel = channel,
						now = now,
						hasReminder = show.start?.let { reminderId(channel.id, it.millis) } in reminderIds,
						onClick = { onShowClick(show) }
					)
				}
			}
		}
	}
}

/** Changes every minute. */
@Composable
private fun currentTime(): DateTime {
	val now by produceState(DateTime.now()) {
		while (true) {
			delay(UPDATE_INTERVAL)
			value = DateTime.now()
		}
	}
	return now
}

/** For example "Sa., 26.12.". */
@Composable
fun formatDate(day: DateTime): String = DateUtils.formatDateTime(
	LocalContext.current,
	day.millis,
	DateUtils.FORMAT_SHOW_WEEKDAY or DateUtils.FORMAT_SHOW_DATE or DateUtils.FORMAT_NO_YEAR or
		DateUtils.FORMAT_NUMERIC_DATE or DateUtils.FORMAT_ABBREV_ALL
)

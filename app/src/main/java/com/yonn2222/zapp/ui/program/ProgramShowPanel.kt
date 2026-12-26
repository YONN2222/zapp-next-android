package com.yonn2222.zapp.ui.program

import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.yonn2222.zapp.R
import com.yonn2222.zapp.data.live.channels.ChannelModel
import com.yonn2222.zapp.data.live.program.ProgramShow
import com.yonn2222.zapp.data.reminders.Reminder
import com.yonn2222.zapp.data.reminders.ReminderRepository
import com.yonn2222.zapp.ui.components.NotificationHint
import com.yonn2222.zapp.ui.components.panel.GlassPanel
import com.yonn2222.zapp.ui.components.panel.PanelAction
import com.yonn2222.zapp.ui.components.panel.PanelText
import com.yonn2222.zapp.ui.components.rememberNotificationRequest
import com.yonn2222.zapp.ui.live.formatTime
import com.yonn2222.zapp.ui.live.playChannel
import com.yonn2222.zapp.ui.theme.isTelevision
import org.joda.time.DateTime
import org.koin.compose.koinInject

/** Everything about a show. Its channel can always be watched, for a later show the user can get a reminder. */
@Composable
fun ProgramShowPanel(channel: ChannelModel, show: ProgramShow, now: DateTime, onDismiss: () -> Unit) {
	val play = playChannel()
	val start = show.start ?: return
	val end = show.end ?: return

	// televisions do not show notifications
	val canRemind = start.isAfter(now) && !isTelevision()

	GlassPanel(show.title, onDismiss) {
		PanelText(
			stringResource(
				R.string.program_show_facts, formatDate(start), formatTime(start), formatTime(end), channel.name
			)
		)
		if (canRemind) {
			ReminderAction(Reminder(channel.id, channel.name, show.title, start.millis, end.millis))
		}
		PanelAction(
			text = stringResource(if (show.isRunning(now)) R.string.watch_live else R.string.watch_channel_live),
			icon = R.drawable.lucide_play,
			onClick = {
				onDismiss()
				play(channel)
			}
		)
		show.description?.let { PanelText(it, Modifier.padding(vertical = 8.dp)) }
	}
}

@Composable
private fun ReminderAction(reminder: Reminder, reminderRepository: ReminderRepository = koinInject()) {
	val reminders by reminderRepository.reminders.collectAsState()
	val isSet = reminders.any { it.id == reminder.id }
	val requestNotifications = rememberNotificationRequest()

	PanelAction(
		text = stringResource(if (isSet) R.string.reminder_remove else R.string.reminder_add),
		icon = if (isSet) R.drawable.lucide_bell_off else R.drawable.lucide_bell,
		onClick = {
			if (!isSet) requestNotifications()
			reminderRepository.toggle(reminder)
		}
	)
	if (isSet) {
		NotificationHint(stringResource(R.string.reminder_hint))
	}
}

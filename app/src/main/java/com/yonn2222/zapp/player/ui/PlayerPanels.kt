package com.yonn2222.zapp.player.ui

import android.text.format.DateUtils
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.yonn2222.zapp.R
import com.yonn2222.zapp.data.live.program.ProgramShow
import com.yonn2222.zapp.data.settings.AppSettings
import com.yonn2222.zapp.data.settings.StreamQualityBucket
import com.yonn2222.zapp.data.usage.UsageEvent
import com.yonn2222.zapp.data.usage.UsageNumbers
import com.yonn2222.zapp.player.Player
import com.yonn2222.zapp.player.SleepTimer
import com.yonn2222.zapp.ui.components.GlassButton
import com.yonn2222.zapp.ui.components.KinoProgressBar
import com.yonn2222.zapp.ui.components.PrimaryButton
import com.yonn2222.zapp.ui.components.panel.GlassPanel
import com.yonn2222.zapp.ui.components.panel.PanelAction
import com.yonn2222.zapp.ui.components.panel.PanelText
import com.yonn2222.zapp.ui.live.formatTime
import com.yonn2222.zapp.ui.theme.KinoType
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.minutes
import kotlinx.coroutines.delay
import org.joda.time.DateTime
import org.koin.compose.koinInject

@Composable
fun OpenPanel(
	player: Player,
	state: PlayerScreenState,
	show: ProgramShow?,
	asksForMobileData: Boolean,
	pageActions: PlayerPageActions
) {
	val languages by player.languages.options.collectAsState()
	val closePanel = { state.openPanel = null }

	if (asksForMobileData) {
		MobileDataPanel(player, pageActions)
		return
	}

	when (state.openPanel) {
		PlayerPanel.Languages -> LanguagePanel(languages, closePanel)
		PlayerPanel.SleepTimer -> SleepTimerPanel(player.sleepTimer, closePanel)
		PlayerPanel.Casting -> player.casting?.let { CastPanel(it, closePanel) }
		PlayerPanel.Program -> show?.let { ProgramPanel(it, closePanel) }
		PlayerPanel.More -> MorePanel(show != null, { state.openPanel = PlayerPanel.Program }, pageActions, closePanel)
		null -> Unit
	}
}

/** @return time the sleep timer still runs, null while it is off */
@Composable
fun timeUntilSleep(timer: SleepTimer): String? {
	val endMillis by timer.endMillis.collectAsState()
	var text by remember { mutableStateOf<String?>(null) }

	LaunchedEffect(endMillis) {
		while (endMillis != null) {
			text = DateUtils.formatElapsedTime(timer.timeLeft.inWholeSeconds.coerceAtLeast(0))
			delay(250.milliseconds)
		}
		text = null
	}

	return text
}

@Composable
private fun SleepTimerPanel(
	timer: SleepTimer,
	onDismiss: () -> Unit,
	usageNumbers: UsageNumbers = koinInject()
) {
	val timeLeft = timeUntilSleep(timer)

	GlassPanel(stringResource(R.string.sleep_timer), onDismiss) {
		if (timeLeft == null) {
			PanelText(stringResource(R.string.sleep_timer_hint), Modifier.padding(bottom = 8.dp))
			MinuteButtons(listOf(15, 30, 60), prefix = "") {
				timer.start(it.minutes)
				usageNumbers.count(UsageEvent.SleepTimerStarted)
				onDismiss()
			}
		} else {
			Text(timeLeft, Modifier.fillMaxWidth(), style = KinoType.Title, textAlign = TextAlign.Center)
			MinuteButtons(listOf(5, 10, 20), prefix = "+") { timer.extend(it.minutes) }
			PrimaryButton(
				text = stringResource(R.string.sleep_timer_stop),
				icon = null,
				onClick = timer::stop,
				modifier = Modifier
					.fillMaxWidth()
					.padding(top = 8.dp)
			)
		}
	}
}

@Composable
private fun MinuteButtons(minutes: List<Int>, prefix: String, onClick: (Int) -> Unit) {
	Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
		minutes.forEach {
			GlassButton(
				text = stringResource(R.string.sleep_timer_minutes, prefix + it),
				icon = null,
				onClick = { onClick(it) },
				modifier = Modifier.weight(1f)
			)
		}
	}
}

/** Asks before a video uses mobile data. Closing it also closes the player, because nothing can be played. */
@Composable
private fun MobileDataPanel(player: Player, pageActions: PlayerPageActions, settings: AppSettings = koinInject()) {
	val quality by settings.mobileQuality.value.collectAsState()

	GlassPanel(stringResource(R.string.mobile_data_title), pageActions.onClose) {
		PanelText(stringResource(R.string.mobile_data_message), Modifier.padding(bottom = 8.dp))
		PanelAction(stringResource(R.string.mobile_data_once), R.drawable.lucide_play, player::useMobileDataOnce)

		if (settings.isKids) {
			// the other answers change a setting of the whole device
			return@GlassPanel
		}

		if (quality == StreamQualityBucket.DISABLED) {
			// already decided, so this is only about one exception
			pageActions.onSettings?.let { PanelAction(stringResource(R.string.settings), R.drawable.lucide_settings, it) }
		} else {
			PanelAction(
				text = stringResource(R.string.mobile_data_always),
				icon = R.drawable.lucide_check,
				onClick = { settings.mobileQuality.set(StreamQualityBucket.MEDIUM) }
			)
			PanelAction(
				text = stringResource(R.string.mobile_data_wifi_only),
				icon = R.drawable.lucide_wifi,
				onClick = {
					settings.mobileQuality.set(StreamQualityBucket.DISABLED)
					pageActions.onClose()
				}
			)
		}
	}
}

@Composable
private fun MorePanel(
	hasProgram: Boolean,
	onProgramClick: () -> Unit,
	pageActions: PlayerPageActions,
	onDismiss: () -> Unit
) {
	GlassPanel(stringResource(R.string.player_more), onDismiss) {
		if (hasProgram) {
			PanelAction(stringResource(R.string.player_program), R.drawable.lucide_info, onProgramClick)
		}
		PanelAction(stringResource(R.string.player_background), R.drawable.lucide_headphones, pageActions.onBackground)
		pageActions.onShare?.let {
			PanelAction(stringResource(R.string.action_share), R.drawable.lucide_share_2, it)
		}
		pageActions.onOtherApp?.let {
			PanelAction(stringResource(R.string.player_other_app), R.drawable.lucide_external_link, it)
		}
	}
}

/** What is on now at a channel. */
@Composable
private fun ProgramPanel(show: ProgramShow, onDismiss: () -> Unit) {
	GlassPanel(show.title, onDismiss) {
		if (show.start != null && show.end != null) {
			PanelText(stringResource(R.string.view_program_info_show_time, formatTime(show.start), formatTime(show.end)))
		}
		show.progressAt(DateTime.now())?.let {
			KinoProgressBar(it, Modifier.padding(horizontal = 12.dp, vertical = 8.dp))
		}
		show.description?.let { PanelText(it) }
	}
}

package com.yonn2222.zapp.ui.settings

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.yonn2222.zapp.R
import com.yonn2222.zapp.data.live.ChannelRepository
import com.yonn2222.zapp.data.live.channels.ChannelModel
import com.yonn2222.zapp.data.settings.AppSettings
import com.yonn2222.zapp.data.settings.LiveFilter
import com.yonn2222.zapp.data.settings.LiveView
import com.yonn2222.zapp.ui.components.panel.GlassPanel
import com.yonn2222.zapp.ui.components.panel.PanelChoice
import com.yonn2222.zapp.ui.components.panel.PanelText
import com.yonn2222.zapp.util.ShortcutHelper
import org.koin.compose.koinInject

private const val MAX_SHORTCUTS = 4

@Composable
fun LiveSettingsScreen(
	onChannelsClick: () -> Unit,
	onBackClick: () -> Unit,
	settings: AppSettings = koinInject()
) {
	ResettablePage(
		title = R.string.nav_live,
		onBackClick = onBackClick,
		onReset = {
			settings.liveView.reset()
			settings.firstLiveFilter.reset()
		}
	) {
		item {
			SettingRow(stringResource(R.string.customize_channels), onChannelsClick)
			ChoiceRow(stringResource(R.string.live_view), settings.liveView, LiveView.entries) { view ->
				stringResource(if (view == LiveView.Cards) R.string.view_cards else R.string.view_list)
			}
			ChoiceRow(stringResource(R.string.first_filter), settings.firstLiveFilter, LiveFilter.entries) { filter ->
				stringResource(liveFilterText(filter))
			}
			if (ShortcutHelper.areShortcutsSupported()) {
				ShortcutsRow()
			}
		}
	}
}

@StringRes
fun liveFilterText(filter: LiveFilter): Int = when (filter) {
	LiveFilter.All -> R.string.live_filter_all
	LiveFilter.Favorites -> R.string.live_filter_favorites
	LiveFilter.Regional -> R.string.live_filter_regional
	LiveFilter.Kids -> R.string.live_filter_kids
}

/** Channels the launcher shows when the user holds the icon of the app. The launcher stores them. */
@Composable
private fun ShortcutsRow(channelRepository: ChannelRepository = koinInject()) {
	val context = LocalContext.current
	val channels = channelRepository.allChannels
	var selectedIds by remember { mutableStateOf(ShortcutHelper.getChannelIdsOfShortcuts(context)) }
	var isOpen by rememberSaveable { mutableStateOf(false) }
	val title = stringResource(R.string.channel_shortcuts)

	fun toggle(channel: ChannelModel) {
		val newIds = if (channel.id in selectedIds) selectedIds - channel.id else selectedIds + channel.id

		if (newIds.size <= MAX_SHORTCUTS) {
			ShortcutHelper.updateShortcutsToChannels(context, channels.filter { it.id in newIds })
			selectedIds = ShortcutHelper.getChannelIdsOfShortcuts(context)
		}
	}

	SettingRow(
		title = title,
		onClick = { isOpen = true },
		detail = channels.filter { it.id in selectedIds }.joinToString { it.name }.ifEmpty { null }
	)

	if (isOpen) {
		GlassPanel(title, onDismiss = { isOpen = false }) {
			PanelText(stringResource(R.string.channel_shortcuts_summary), Modifier.padding(bottom = 8.dp))
			channels.forEach { channel ->
				PanelChoice(channel.name, isSelected = channel.id in selectedIds, onClick = { toggle(channel) })
			}
		}
	}
}

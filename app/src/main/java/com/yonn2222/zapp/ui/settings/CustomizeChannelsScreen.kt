package com.yonn2222.zapp.ui.settings

import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.yonn2222.zapp.R
import com.yonn2222.zapp.data.live.ChannelRepository
import com.yonn2222.zapp.data.settings.AppSettings
import com.yonn2222.zapp.ui.components.HeaderPage
import org.koin.compose.koinInject

/** Order and visibility of the channels, for the live page and for the player. */
@Composable
fun CustomizeChannelsScreen(
	onBackClick: () -> Unit,
	settings: AppSettings = koinInject(),
	channelRepository: ChannelRepository = koinInject()
) {
	val entries = channelRepository.allChannels.map { Entry(it.id, it.name, it.drawableId) }
	val listState = rememberLazyListState()
	val entryListState = rememberEntryListState(entries, settings.channels, listState)

	HeaderPage(stringResource(R.string.customize_channels), onBackClick, listState = listState) {
		entryList(entryListState)

		item { ResetButton(stringResource(R.string.reset_order_question), settings.channels::reset) }
	}
}

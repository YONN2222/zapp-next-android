package com.yonn2222.zapp.player.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import com.yonn2222.zapp.data.live.ChannelRepository
import com.yonn2222.zapp.data.live.channels.ChannelModel
import com.yonn2222.zapp.data.live.program.ProgramRepository
import com.yonn2222.zapp.data.live.program.ProgramShow
import kotlin.time.Duration.Companion.minutes
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import org.koin.compose.koinInject

private val UPDATE_INTERVAL = 1.minutes

data class ChannelNeighbours(val previous: ChannelModel? = null, val next: ChannelModel? = null)

/** Channels before and after this one in the order of the user. */
@Composable
fun channelNeighbours(channelId: String?, channelRepository: ChannelRepository = koinInject()): ChannelNeighbours {
	val neighbours by produceState(ChannelNeighbours(), channelId) {
		// reads files
		val channels = withContext(Dispatchers.IO) { channelRepository.getChannelList().list }
		val index = channels.indexOfFirst { it.id == channelId }

		value = if (index == -1) {
			ChannelNeighbours()
		} else {
			ChannelNeighbours(channels.getOrNull(index - 1), channels.getOrNull(index + 1))
		}
	}
	return neighbours
}

/** @return null for everything that is not a channel and if nothing is known */
@Composable
fun currentShow(channelId: String?, programRepository: ProgramRepository = koinInject()): ProgramShow? {
	val show by produceState<ProgramShow?>(null, channelId) {
		value = null
		while (channelId != null) {
			value = programRepository.getPrograms(listOf(channelId))[channelId]?.current
			delay(UPDATE_INTERVAL)
		}
	}
	return show
}

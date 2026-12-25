package com.yonn2222.zapp.ui.live

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.yonn2222.zapp.data.live.ChannelRepository
import com.yonn2222.zapp.data.live.ChosenRegions
import com.yonn2222.zapp.data.live.channels.ChannelModel
import com.yonn2222.zapp.data.live.filterChannels
import com.yonn2222.zapp.data.live.program.ChannelProgram
import com.yonn2222.zapp.data.live.program.ProgramRepository
import com.yonn2222.zapp.data.live.regionalVariants
import com.yonn2222.zapp.data.settings.AppSettings
import com.yonn2222.zapp.data.settings.LiveFilter
import kotlin.time.Duration.Companion.minutes
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import org.joda.time.DateTime

private val UPDATE_INTERVAL = 1.minutes

/** A channel with what is on [now]. */
data class LiveChannel(val channel: ChannelModel, val program: ChannelProgram?, val now: DateTime)

/** Channels in the order of the user and their programme, for the live page and for home. */
class LiveViewModel(
	channelRepository: ChannelRepository,
	private val programRepository: ProgramRepository,
	private val settings: AppSettings
) : ViewModel() {

	private data class Programs(val byChannel: Map<String, ChannelProgram>, val loadedAt: DateTime)

	private val programs = MutableStateFlow(Programs(emptyMap(), DateTime.now()))

	/** Children only have one channel and no choice. */
	val filter = MutableStateFlow(if (settings.isKids) LiveFilter.All else settings.firstLiveFilter.value.value)
	val favoriteIds = settings.favoriteChannels.value

	/** Null until they are loaded. */
	private val visibleChannels: StateFlow<List<ChannelModel>?> = settings.channels.value
		.map { channelRepository.getChannelList().list.toList() }
		// reads files
		.flowOn(Dispatchers.IO)
		.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

	/** Null until they are loaded. */
	val channels: StateFlow<List<LiveChannel>?> = liveChannels(filter)

	/** For home and the panel of a channel, where nothing can be filtered. */
	val allChannels: StateFlow<List<LiveChannel>?> = liveChannels(flowOf(LiveFilter.All))

	/** Runs as long as the page is visible. */
	suspend fun keepProgramsUpToDate() {
		visibleChannels.filterNotNull().collectLatest { channels ->
			while (true) {
				programs.value = Programs(programRepository.getPrograms(channels.map { it.id }), DateTime.now())
				delay(UPDATE_INTERVAL)
			}
		}
	}

	fun variantsOf(channel: ChannelModel): List<ChannelModel> {
		return regionalVariants(channel, visibleChannels.value.orEmpty())
	}

	fun chooseRegion(channel: ChannelModel) {
		settings.liveRegions.set(ChosenRegions(settings.liveRegions.value.value).choose(channel.id).channelIds)
	}

	fun toggleFavorite(channel: ChannelModel) {
		val ids = favoriteIds.value
		settings.favoriteChannels.set(if (channel.id in ids) ids - channel.id else ids + channel.id)
	}

	fun show(filter: LiveFilter) {
		this.filter.value = filter
	}

	private fun liveChannels(filter: Flow<LiveFilter>): StateFlow<List<LiveChannel>?> = combine(
		visibleChannels.filterNotNull(),
		filter,
		favoriteIds,
		settings.liveRegions.value,
		programs
	) { channels, chosenFilter, favoriteIds, regions, programs ->
		filterChannels(channels, chosenFilter, favoriteIds, ChosenRegions(regions))
			.map { LiveChannel(it, programs.byChannel[it.id], programs.loadedAt) }
	}.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)
}

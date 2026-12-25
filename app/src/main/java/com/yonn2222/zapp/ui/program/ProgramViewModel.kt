package com.yonn2222.zapp.ui.program

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.yonn2222.zapp.data.live.ChannelRepository
import com.yonn2222.zapp.data.live.ChosenRegions
import com.yonn2222.zapp.data.live.channels.ChannelModel
import com.yonn2222.zapp.data.live.filterChannels
import com.yonn2222.zapp.data.live.program.ProgramRepository
import com.yonn2222.zapp.data.live.program.ProgramShow
import com.yonn2222.zapp.data.settings.AppSettings
import com.yonn2222.zapp.data.settings.LiveFilter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.joda.time.LocalDate

/** All shows of a channel on one day. */
data class ChannelDay(val channel: ChannelModel, val shows: List<ProgramShow>)

/** @param channels empty while loading and after a failure */
data class ProgramState(
	val day: LocalDate,
	val channels: List<ChannelDay> = emptyList(),
	val isLoading: Boolean = true
)

class ProgramViewModel(
	private val channelRepository: ChannelRepository,
	private val programRepository: ProgramRepository,
	private val settings: AppSettings
) : ViewModel() {

	private val _days = MutableStateFlow(programRepository.days())
	val days: StateFlow<List<LocalDate>> = _days

	private val _state = MutableStateFlow(ProgramState(days.value.first()))
	val state: StateFlow<ProgramState> = _state

	private var loadJob: Job? = null

	init {
		show(days.value.first())
	}

	/** The page can stay open over night. */
	fun updateDays() {
		_days.value = programRepository.days()
		if (state.value.day !in days.value) show(days.value.first())
	}

	fun show(day: LocalDate) {
		loadJob?.cancel()
		loadJob = viewModelScope.launch {
			_state.value = ProgramState(day)
			val channels = loadChannels()
			val shows = programRepository.getDay(channels.map { it.id }, day).orEmpty()

			_state.value = ProgramState(
				day = day,
				channels = channels.mapNotNull { channel -> shows[channel.id]?.let { ChannelDay(channel, it) } },
				isLoading = false
			)
		}
	}

	/** The same ones as on the live page, with one region per broadcaster. */
	private suspend fun loadChannels(): List<ChannelModel> = withContext(Dispatchers.IO) {
		filterChannels(
			channels = channelRepository.getChannelList().list.toList(),
			filter = LiveFilter.All,
			favoriteIds = emptySet(),
			regions = ChosenRegions(settings.liveRegions.value.value)
		)
	}
}

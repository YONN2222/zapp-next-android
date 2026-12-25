package com.yonn2222.zapp.data.history

import com.yonn2222.zapp.data.catalog.ChannelTable
import com.yonn2222.zapp.data.library.ZappDatabase
import com.yonn2222.zapp.data.profiles.ActiveProfile
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map

/** What the active profile has watched. Only leaves the device if the user syncs it with the own cloud. */
class HistoryRepository(
	database: ZappDatabase,
	private val activeProfile: ActiveProfile,
	private val channelTable: ChannelTable
) {

	private val dao = database.historyDao()

	/** The last one first. New entries follow while a video is playing, at most every ten seconds. */
	@OptIn(ExperimentalCoroutinesApi::class)
	fun getEntries(): Flow<List<HistoryEntry>> {
		return activeProfile.id
			.flatMapLatest { dao.getAll(it) }
			.map { records -> records.map { it.entry.withChannelName(channelTable) } }
	}

	/** Also removes the other times of the video on this day, the last of them would take its place. */
	suspend fun remove(entry: HistoryEntry) {
		getEntries().first()
			.filter { it.showId == entry.showId && it.day == entry.day }
			.forEach { dao.delete(it.id, activeProfile.id.value) }
	}

	suspend fun removeAll() = dao.deleteAll(activeProfile.id.value)
}

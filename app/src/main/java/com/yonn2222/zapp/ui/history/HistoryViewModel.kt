package com.yonn2222.zapp.ui.history

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.yonn2222.zapp.data.history.HistoryEntry
import com.yonn2222.zapp.data.history.HistoryRepository
import com.yonn2222.zapp.data.history.WatchStatistics
import com.yonn2222.zapp.data.history.YearInReview
import com.yonn2222.zapp.data.history.historyDays
import com.yonn2222.zapp.data.history.offeredYears
import com.yonn2222.zapp.data.history.watchStatistics
import com.yonn2222.zapp.data.settings.AppSettings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import org.joda.time.LocalDate

/** For the pages "Verlauf" and "Statistik". */
class HistoryViewModel(private val repository: HistoryRepository, settings: AppSettings) : ViewModel() {

	/** Those of "Dein Zapp-Jahr", null while they are read and if the history is off. */
	val years: StateFlow<List<YearInReview>?> =
		combine(repository.getEntries(), settings.remembersHistory.value) { entries, remembers ->
			if (remembers && !settings.isKids) offeredYears(entries) else null
		}
			.flowOn(Dispatchers.Default)
			.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

	/** The last day first, null until the history is read. */
	val days: StateFlow<Map<LocalDate, List<HistoryEntry>>?> = repository.getEntries()
		.map { historyDays(it) }
		.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

	/** Null until the history is read. */
	val statistics: StateFlow<WatchStatistics?> = repository.getEntries()
		.map { watchStatistics(it) }
		.flowOn(Dispatchers.Default)
		.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

	fun remove(entry: HistoryEntry) {
		viewModelScope.launch { repository.remove(entry) }
	}
}

package com.yonn2222.zapp.ui.settings

import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.res.stringResource
import com.yonn2222.zapp.R
import com.yonn2222.zapp.data.history.HistoryRepository
import com.yonn2222.zapp.data.library.MediathekRepository
import com.yonn2222.zapp.data.library.SavedItemRepository
import com.yonn2222.zapp.data.search.SearchRepository
import com.yonn2222.zapp.data.settings.AppSettings
import com.yonn2222.zapp.ui.components.HeaderPage
import kotlinx.coroutines.launch
import org.koin.compose.koinInject

@Composable
fun HistorySettingsScreen(
	onBackClick: () -> Unit,
	settings: AppSettings = koinInject(),
	mediathekRepository: MediathekRepository = koinInject(),
	historyRepository: HistoryRepository = koinInject(),
	savedItemRepository: SavedItemRepository = koinInject(),
	searchRepository: SearchRepository = koinInject()
) {
	val scope = rememberCoroutineScope()

	HeaderPage(stringResource(R.string.history), onBackClick) {
		item {
			SwitchRow(
				stringResource(R.string.remember_history),
				settings.remembersHistory,
				stringResource(R.string.remember_history_description)
			)
			ConfirmedRow(
				title = stringResource(R.string.delete_history_title),
				detail = countText(historyRepository.getEntries()),
				question = stringResource(R.string.delete_history_message),
				icon = R.drawable.lucide_trash_2
			) {
				scope.launch { historyRepository.removeAll() }
			}
			ConfirmedRow(
				title = stringResource(R.string.reset_progress),
				detail = countText(mediathekRepository.getStartedShows()),
				question = stringResource(R.string.reset_progress_question),
				icon = R.drawable.lucide_rotate_ccw
			) {
				scope.launch { mediathekRepository.resetAllPlaybackPositions() }
			}
			ConfirmedRow(
				title = stringResource(R.string.delete_saved_title),
				detail = countText(savedItemRepository.getSavedTitles()),
				question = stringResource(R.string.delete_saved_message),
				icon = R.drawable.lucide_trash_2
			) {
				scope.launch { savedItemRepository.removeAll() }
			}
			ConfirmedRow(
				title = stringResource(R.string.forget_searches),
				detail = countText(searchRepository.getLastQueries(Int.MAX_VALUE), R.plurals.searches_count),
				question = stringResource(R.string.forget_searches_question),
				icon = R.drawable.lucide_trash_2
			) {
				scope.launch { searchRepository.deleteAllQueries() }
			}
		}
	}
}

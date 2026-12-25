package com.yonn2222.zapp.ui.settings

import android.text.format.Formatter
import androidx.annotation.DrawableRes
import androidx.annotation.PluralsRes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import com.yonn2222.zapp.BuildConfig
import com.yonn2222.zapp.R
import com.yonn2222.zapp.data.CacheStorage
import com.yonn2222.zapp.data.library.MediathekRepository
import com.yonn2222.zapp.data.profiles.ActiveProfile
import com.yonn2222.zapp.data.settings.AppSettings
import com.yonn2222.zapp.download.DownloadController
import com.yonn2222.zapp.ui.components.HeaderPage
import com.yonn2222.zapp.ui.components.panel.ConfirmPanel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import org.koin.compose.koinInject

@Composable
fun StorageScreen(
	onBackClick: () -> Unit,
	settings: AppSettings = koinInject(),
	cacheStorage: CacheStorage = koinInject(),
	downloadController: DownloadController = koinInject(),
	activeProfile: ActiveProfile = koinInject(),
	library: MediathekRepository = koinInject()
) {
	val context = LocalContext.current
	val scope = rememberCoroutineScope()
	var clearCount by remember { mutableIntStateOf(0) }
	val cacheSize by produceState<Long?>(null, clearCount) { value = cacheStorage.size() }

	HeaderPage(stringResource(SettingsPage.Storage.title), onBackClick) {
		item {
			if (BuildConfig.DOWNLOADS_ENABLED) {
				SwitchRow(stringResource(R.string.downloads_only_wifi), settings.downloadsOnlyOnWifi)
				SwitchRow(
					stringResource(R.string.downloads_sd_card),
					settings.downloadsToSdCard,
					stringResource(R.string.downloads_sd_card_summary)
				)
				ConfirmedRow(
					title = stringResource(R.string.delete_downloads_title),
					detail = countText(library.getDownloads()),
					question = stringResource(R.string.delete_downloads_message),
					icon = R.drawable.lucide_trash_2
				) {
					scope.launch { downloadController.deleteAllOf(activeProfile.id.value) }
				}
			}
			ConfirmedRow(
				title = stringResource(R.string.clear_cache),
				detail = cacheSize?.let { Formatter.formatShortFileSize(context, it) },
				question = stringResource(R.string.clear_cache_question),
				icon = R.drawable.lucide_trash_2
			) {
				scope.launch {
					cacheStorage.clear()
					clearCount++
				}
			}
		}
	}
}

/** @return for example "3 Titel", null while the number is unknown and if there is nothing */
@Composable
fun countText(entries: Flow<List<*>>, @PluralsRes text: Int = R.plurals.titles_count): String? {
	val count by remember { entries.map { it.size } }.collectAsState(0)
	return if (count == 0) null else pluralStringResource(text, count, count)
}

/** Asks before it does something that can not be undone. */
@Composable
fun ConfirmedRow(
	title: String,
	detail: String?,
	question: String,
	@DrawableRes icon: Int,
	onConfirm: () -> Unit
) {
	var isOpen by rememberSaveable { mutableStateOf(false) }

	SettingRow(title, onClick = { isOpen = true }, detail = detail)

	if (isOpen) {
		ConfirmPanel(title, icon, question, onConfirm, onDismiss = { isOpen = false })
	}
}

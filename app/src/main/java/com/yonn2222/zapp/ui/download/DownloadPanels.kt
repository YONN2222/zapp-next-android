package com.yonn2222.zapp.ui.download

import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleStartEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.yonn2222.zapp.R
import com.yonn2222.zapp.data.library.DownloadStatus
import com.yonn2222.zapp.data.library.MediathekShow
import com.yonn2222.zapp.data.library.PersistedMediathekShow
import com.yonn2222.zapp.data.library.Quality
import com.yonn2222.zapp.data.usage.UsageEvent
import com.yonn2222.zapp.data.usage.UsageNumbers
import com.yonn2222.zapp.ui.components.KinoProgressBar
import com.yonn2222.zapp.ui.components.panel.GlassPanel
import com.yonn2222.zapp.ui.components.panel.ItemAction
import com.yonn2222.zapp.ui.components.panel.PanelAction
import com.yonn2222.zapp.ui.components.panel.PanelActions
import com.yonn2222.zapp.ui.components.panel.PanelText
import com.yonn2222.zapp.ui.components.rememberNotificationRequest
import org.koin.compose.koinInject

/**
 * Put this once on every page with download buttons.
 *
 * @param moreActions what the page offers for a download besides the usual
 */
@Composable
fun DownloadPanels(
	viewModel: DownloadViewModel,
	moreActions: (PersistedMediathekShow) -> List<ItemAction> = { emptyList() },
	usageNumbers: UsageNumbers = koinInject()
) {
	val panel by viewModel.panel.collectAsStateWithLifecycle()
	val downloads by viewModel.downloads.collectAsStateWithLifecycle()
	val close = viewModel::closePanel

	// files can be deleted and space freed while the app is in the background
	LifecycleStartEffect(viewModel) {
		viewModel.refresh()
		onStopOrDispose { }
	}

	when (val current = panel) {
		null -> {}

		is DownloadPanel.ChooseQuality -> QualityPanel(
			show = current.show,
			onDismiss = close,
			onQualityPick = { quality ->
				close()
				viewModel.start(current.show, quality)
				usageNumbers.count(UsageEvent.DownloadStarted)
			}
		)

		is DownloadPanel.Manage -> downloads[current.libraryId]?.let { download ->
			GlassPanel(download.mediathekShow.title, close) {
				DownloadState(download)
				PanelActions(moreActions(download) + viewModel.actions(download), onDone = close)
			}
		}

		is DownloadPanel.ConfirmDelete -> downloads[current.libraryId]?.let { download ->
			GlassPanel(download.mediathekShow.title, close) {
				PanelText(stringResource(R.string.download_delete_question))
				PanelAction(
					text = stringResource(R.string.download_delete),
					icon = R.drawable.lucide_trash_2,
					onClick = {
						close()
						viewModel.delete(download)
					},
					isDestructive = true
				)
				PanelAction(stringResource(R.string.cancel), R.drawable.lucide_x, close)
			}
		}

		is DownloadPanel.Failure -> GlassPanel(stringResource(R.string.download_error_title), close) {
			PanelText(downloadErrorText(current.error), Modifier.padding(bottom = 12.dp))
		}
	}
}

@Composable
private fun QualityPanel(show: MediathekShow, onDismiss: () -> Unit, onQualityPick: (Quality) -> Unit) {
	val requestNotifications = rememberNotificationRequest()

	GlassPanel(stringResource(R.string.download_choose_quality), onDismiss) {
		show.supportedDownloadQualities.reversed().forEach { quality ->
			PanelAction(
				text = stringResource(quality.labelResId),
				icon = R.drawable.lucide_download,
				onClick = {
					// the progress is shown as a notification, the download also works without it
					requestNotifications()
					onQualityPick(quality)
				}
			)
		}
	}
}

@Composable
private fun DownloadState(download: PersistedMediathekShow) {
	PanelText(downloadStatusText(download))

	val error = download.downloadError
	if (download.downloadStatus == DownloadStatus.FAILED && error != null) {
		PanelText(stringResource(error.text))
	}

	if (download.downloadStatus.isUnfinished || download.downloadStatus == DownloadStatus.PAUSED) {
		KinoProgressBar(
			progress = download.downloadProgress / 100f,
			modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
		)
	}
}

package com.yonn2222.zapp.ui.download

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.yonn2222.zapp.R
import com.yonn2222.zapp.data.catalog.AgeBlockedException
import com.yonn2222.zapp.data.catalog.BroadcasterRestsException
import com.yonn2222.zapp.data.catalog.GeoBlockedException
import com.yonn2222.zapp.data.library.DownloadStatus
import com.yonn2222.zapp.data.library.PersistedMediathekShow
import com.yonn2222.zapp.download.DownloadFailedException
import com.yonn2222.zapp.ui.components.playbackErrorText

@Composable
fun downloadStatusText(download: PersistedMediathekShow): String {
	return when (download.downloadStatus) {
		DownloadStatus.COMPLETED -> stringResource(R.string.downloaded)
		DownloadStatus.FAILED -> stringResource(R.string.download_failed)
		DownloadStatus.PAUSED -> stringResource(R.string.download_paused, download.downloadProgress)
		DownloadStatus.WAITING_FOR_WIFI -> stringResource(R.string.download_waiting_wifi)
		DownloadStatus.WAITING_FOR_INTERNET -> stringResource(R.string.download_waiting_internet)
		DownloadStatus.WAITING_FOR_SPACE -> stringResource(R.string.download_waiting_space)
		DownloadStatus.FILE_MISSING -> stringResource(R.string.download_file_missing)
		else -> stringResource(R.string.download_percent, download.downloadProgress)
	}
}

/** Says why a download could not be started. */
@Composable
fun downloadErrorText(error: Exception): String {
	return when (error) {
		is GeoBlockedException, is AgeBlockedException, is BroadcasterRestsException -> playbackErrorText(error)
		is DownloadFailedException -> stringResource(R.string.download_not_offered)
		else -> stringResource(R.string.download_not_started)
	}
}

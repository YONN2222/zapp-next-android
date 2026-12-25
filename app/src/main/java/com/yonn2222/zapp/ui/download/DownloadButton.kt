package com.yonn2222.zapp.ui.download

import androidx.annotation.DrawableRes
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.yonn2222.zapp.BuildConfig
import com.yonn2222.zapp.R
import com.yonn2222.zapp.data.catalog.CatalogItem
import com.yonn2222.zapp.data.library.DownloadStatus
import com.yonn2222.zapp.data.library.MediathekShow
import com.yonn2222.zapp.data.library.PersistedMediathekShow
import com.yonn2222.zapp.ui.components.GlassButton
import com.yonn2222.zapp.ui.components.GlassIconButton
import com.yonn2222.zapp.ui.theme.KinoColors
import com.yonn2222.zapp.ui.theme.KinoType

/** Whether a video can be downloaded. */
enum class DownloadOffer {
	/** The button already has its place, so nothing jumps when the answer comes. */
	Loading,
	Allowed,
	Refused,
	/** For a video that can not be played either. */
	None;

	companion object {
		/** @param shows the same video of several broadcasters, one with something to store is enough */
		fun of(shows: List<MediathekShow>) = if (shows.any { it.hasAnyDownloadQuality() }) Allowed else Refused
	}
}

/**
 * Full width button that also tells the state of the download.
 *
 * @param libraryIds of the same video at all broadcasters
 * @param offer existing downloads are always shown
 */
@Composable
fun DownloadButton(
	libraryIds: List<String>,
	offer: DownloadOffer,
	viewModel: DownloadViewModel,
	onClick: () -> Unit,
	modifier: Modifier = Modifier
) {
	val downloads by viewModel.downloads.collectAsStateWithLifecycle()
	val loadingId by viewModel.loadingId.collectAsStateWithLifecycle()
	val download = libraryIds.firstNotNullOfOrNull { downloads[it] }

	if (download == null && (offer == DownloadOffer.None || !BuildConfig.DOWNLOADS_ENABLED)) {
		return
	}
	if (download == null && offer == DownloadOffer.Refused) {
		// as high as the button before it, so nothing below moves
		NoDownloadText(modifier.heightIn(min = 48.dp).wrapContentHeight())
		return
	}

	GlassButton(
		text = when {
			loadingId in libraryIds -> stringResource(R.string.loading)
			download != null -> downloadStatusText(download)
			else -> stringResource(R.string.download)
		},
		icon = downloadIcon(download),
		onClick = onClick,
		modifier = modifier.fillMaxWidth(),
		isEnabled = download != null || offer == DownloadOffer.Allowed
	)
}

/** A missing button alone looks like a fault. */
@Composable
fun NoDownloadText(modifier: Modifier = Modifier) {
	Text(stringResource(R.string.download_not_offered), modifier, color = KinoColors.TextSecondary, style = KinoType.Meta)
}

/** Round button for lists, where it is not known yet whether there is a file. */
@Composable
fun DownloadIconButton(
	item: CatalogItem,
	viewModel: DownloadViewModel,
	libraryIds: List<String>,
	modifier: Modifier = Modifier,
	isEnabled: Boolean = true
) {
	val downloads by viewModel.downloads.collectAsStateWithLifecycle()
	val loadingId by viewModel.loadingId.collectAsStateWithLifecycle()
	val download = libraryIds.firstNotNullOfOrNull { downloads[it] }

	if (download == null && !BuildConfig.DOWNLOADS_ENABLED) {
		return
	}

	val state = download?.let { downloadStatusText(it) } ?: stringResource(R.string.download)
	val isStarting = loadingId in libraryIds || download?.downloadStatus == DownloadStatus.QUEUED

	Box(modifier) {
		GlassIconButton(
			icon = downloadIcon(download),
			contentDescription = "$state, ${item.title}",
			onClick = { viewModel.open(item) },
			iconSize = 20.dp,
			isEnabled = isEnabled
		)

		// the button already tells the state
		val ringModifier = Modifier
			.matchParentSize()
			.padding(3.dp)
			.clearAndSetSemantics {}

		if (isStarting) {
			CircularProgressIndicator(ringModifier, color = KinoColors.Text, strokeWidth = 2.dp)
		} else if (download?.downloadStatus?.isUnfinished == true) {
			CircularProgressIndicator(
				progress = { download.downloadProgress / 100f },
				modifier = ringModifier,
				color = KinoColors.Text,
				strokeWidth = 2.dp,
				trackColor = Color.Transparent
			)
		}
	}
}

@DrawableRes
private fun downloadIcon(download: PersistedMediathekShow?): Int = when (download?.downloadStatus) {
	DownloadStatus.COMPLETED -> R.drawable.lucide_check
	DownloadStatus.PAUSED -> R.drawable.lucide_pause
	DownloadStatus.FAILED, DownloadStatus.FILE_MISSING -> R.drawable.lucide_rotate_cw
	else -> R.drawable.lucide_download
}

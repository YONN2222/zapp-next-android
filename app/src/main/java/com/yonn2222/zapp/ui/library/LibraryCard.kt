package com.yonn2222.zapp.ui.library

import android.net.Uri
import android.text.format.Formatter
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import com.yonn2222.zapp.R
import com.yonn2222.zapp.data.catalog.withoutSeries
import com.yonn2222.zapp.data.library.DownloadStatus
import com.yonn2222.zapp.data.library.PersistedMediathekShow
import com.yonn2222.zapp.download.DownloadCovers
import com.yonn2222.zapp.ui.components.CatalogCard
import com.yonn2222.zapp.ui.components.LandscapeCard
import com.yonn2222.zapp.ui.components.expiryText
import com.yonn2222.zapp.ui.download.downloadStatusText
import org.koin.compose.koinInject

@Composable
fun LibraryCard(
	entry: LibraryEntry,
	isPoster: Boolean,
	onClick: () -> Unit,
	onLongClick: () -> Unit,
	modifier: Modifier = Modifier
) {
	when (entry) {
		is LibraryEntry.Started -> StartedShowCard(entry.show, onClick, modifier, onLongClick)
		is LibraryEntry.Saved -> CatalogCard(
			entry.item, isPoster, onClick, modifier, onLongClick, note = expiryText(entry.item.availableUntil)
		)
		is LibraryEntry.SavedVideo -> LandscapeCard(
			title = entry.title.withoutSeries(entry.show.topic),
			imageUrl = entry.show.imageUrl,
			onClick = onClick,
			modifier = modifier,
			// the end comes first, because long texts are cut off
			subtitle = listOfNotNull(expiryText(entry.show.availableUntil), entry.show.topic).joinToString(", "),
			onLongClick = onLongClick,
			description = entry.show.description
		)

		is LibraryEntry.Download -> DownloadCard(entry.show, onClick, modifier, onLongClick)
	}
}

/** Started video with its progress. */
@Composable
fun StartedShowCard(
	show: PersistedMediathekShow,
	onClick: () -> Unit,
	modifier: Modifier = Modifier,
	onLongClick: (() -> Unit)? = null
) {
	val video = show.mediathekShow
	val remaining = stringResource(R.string.remaining_minutes, show.remainingMinutes)
	val topic = video.topic.trim()
	val isPartOfSeries = topic.isNotEmpty() && topic != video.title.trim()

	LandscapeCard(
		title = topic.ifEmpty { video.title },
		imageUrl = video.imageUrl,
		onClick = onClick,
		modifier = modifier,
		// first the times, because long titles are cut off
		subtitle = listOfNotNull(expiryText(video.availableUntil), remaining, video.title.withoutSeries(topic).takeIf { isPartOfSeries })
			.joinToString(", "),
		progress = show.progress,
		onLongClick = onLongClick,
		description = video.description
	)
}

/** Finished ones show their size, all others how far they are. */
@Composable
private fun DownloadCard(
	download: PersistedMediathekShow,
	onClick: () -> Unit,
	modifier: Modifier,
	onLongClick: () -> Unit,
	covers: DownloadCovers = koinInject()
) {
	val cover = covers.find(download.id)?.let { Uri.fromFile(it).toString() }
	val video = download.mediathekShow
	val isFinished = download.downloadedFile != null
	val size = download.downloadSize.takeIf { it > 0 }
		?.let { Formatter.formatShortFileSize(LocalContext.current, it) }
	val topic = video.topic.takeIf { it.isNotBlank() && it.trim() != video.title.trim() }

	LandscapeCard(
		title = video.title.withoutSeries(topic),
		imageUrl = cover ?: video.imageUrl,
		onClick = onClick,
		modifier = modifier,
		subtitle = listOfNotNull(if (isFinished) size else downloadStatusText(download), topic)
			.joinToString(", ")
			.ifEmpty { video.channel },
		progress = (download.downloadProgress / 100f).takeIf {
			download.downloadStatus.isUnfinished || download.downloadStatus == DownloadStatus.PAUSED
		},
		onLongClick = onLongClick,
		description = video.description
	)
}

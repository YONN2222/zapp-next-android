package com.yonn2222.zapp.ui.details

import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.yonn2222.zapp.R
import com.yonn2222.zapp.data.catalog.CatalogItem
import com.yonn2222.zapp.data.catalog.ChannelTable
import com.yonn2222.zapp.data.catalog.united.UnitedEpisode
import com.yonn2222.zapp.data.catalog.united.UnitedSeason
import com.yonn2222.zapp.ui.components.LoadingIndicator
import com.yonn2222.zapp.ui.components.endOfList
import com.yonn2222.zapp.ui.components.panel.GlassPanel
import com.yonn2222.zapp.ui.components.panel.ItemAction
import com.yonn2222.zapp.ui.components.panel.PanelActions
import com.yonn2222.zapp.ui.components.panel.accessibilityActions
import com.yonn2222.zapp.ui.download.DownloadIconButton
import com.yonn2222.zapp.ui.download.DownloadViewModel
import com.yonn2222.zapp.ui.theme.KinoColors
import com.yonn2222.zapp.ui.theme.KinoSpacing
import com.yonn2222.zapp.ui.theme.KinoType

/** Season choice and episodes of the chosen season. */
fun LazyListScope.episodeItems(
	state: DetailsState,
	channelTable: ChannelTable,
	downloadViewModel: DownloadViewModel,
	onSeasonPick: (String) -> Unit,
	onLoadMore: () -> Unit,
	onPlayClick: (CatalogItem) -> Unit,
	onMarkWatched: (List<CatalogItem>) -> Unit,
	onMarkUnwatched: (List<String>) -> Unit
) {
	val season = state.season

	if (season == null || state.isLoading && season.episodes.isEmpty()) {
		when {
			state.isLoading -> item { LoadingIndicator() }
			state.error == null -> item { NoEpisodes() }
		}
		return
	}

	item { SeasonPicker(state.seasons.map { it.title }, season.title, onSeasonPick) }

	val showsChannel = hasSeveralSources(season)

	items(season.episodes, key = { it.shown.item.libraryId }) { episode ->
		val item = episode.shown.item
		val downloads by downloadViewModel.downloads.collectAsStateWithLifecycle()
		val isBlocked = episode.isBlocked && episode.libraryIds.none { downloads[it]?.downloadedFile != null }
		var isOpen by rememberSaveable { mutableStateOf(false) }
		val actions = episodeActions(state, season, episode, onMarkWatched, onMarkUnwatched)

		if (isOpen) {
			GlassPanel(item.title, onDismiss = { isOpen = false }) {
				PanelActions(actions, onDone = { isOpen = false })
			}
		}

		EpisodeRow(
			modifier = Modifier.accessibilityActions(actions),
			onLongClick = { isOpen = true },
			episode = episode.shown.copy(number = episode.number, availableUntil = episode.availableUntil),
			series = state.item.title,
			progress = state.lastStarted(episode.libraryIds)?.progress,
			isBlocked = isBlocked,
			channel = channelsOf(episode, channelTable).takeIf { showsChannel },
			onClick = { onPlayClick(item) },
			// an existing download keeps its button
			downloadButton = {
				if (!isBlocked || episode.libraryIds.any { it in downloads }) DownloadIconButton(item, downloadViewModel, episode.libraryIds)
			}
		)
	}

	if (season.episodes.isEmpty() && !state.isLoadingEpisodes && !state.haveEpisodesFailed) {
		item { NoEpisodes() }
	}
	endOfList(state.isLoadingEpisodes, state.haveEpisodesFailed, onRetryClick = onLoadMore)
}

/** The channels of the episodes only say something if not all come from the same ones. */
fun hasSeveralSources(season: UnitedSeason): Boolean =
	season.episodes.map { episode -> episode.offers.map { it.item.source } }.distinct().size > 1

/** @return null if they are unknown */
fun channelsOf(episode: UnitedEpisode, channelTable: ChannelTable): String? =
	episode.offers.mapNotNull { it.item.channel }.map(channelTable::nameOf).distinct().joinToString(", ").ifEmpty { null }

/** What a long press on an episode offers. */
fun episodeActions(
	state: DetailsState,
	season: UnitedSeason,
	episode: UnitedEpisode,
	onMarkWatched: (List<CatalogItem>) -> Unit,
	onMarkUnwatched: (List<String>) -> Unit
): List<ItemAction> = buildList {
	val isWatched = state.lastStarted(episode.libraryIds)?.isFinished == true

	add(
		if (isWatched) {
			ItemAction(R.string.mark_unwatched, R.drawable.lucide_x) { onMarkUnwatched(episode.libraryIds) }
		} else {
			ItemAction(R.string.mark_watched, R.drawable.lucide_check) { onMarkWatched(listOf(episode.shown.item)) }
		}
	)
	if (season.episodes.size > 1) {
		add(
			ItemAction(R.string.mark_season_watched, R.drawable.lucide_check) {
				onMarkWatched(season.episodes.map { it.shown.item })
			}
		)
	}
}

@Composable
fun NoEpisodes() {
	Text(
		text = stringResource(R.string.no_episodes),
		modifier = Modifier.padding(horizontal = KinoSpacing.PageMargin),
		color = KinoColors.TextSecondary,
		style = KinoType.Facts
	)
}

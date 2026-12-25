package com.yonn2222.zapp.ui.television

import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.yonn2222.zapp.BuildConfig
import com.yonn2222.zapp.R
import com.yonn2222.zapp.data.catalog.CatalogItem
import com.yonn2222.zapp.data.catalog.ChannelTable
import com.yonn2222.zapp.data.catalog.JoinedRow
import com.yonn2222.zapp.data.catalog.united.UnitedEpisode
import com.yonn2222.zapp.data.catalog.united.UnitedSeason
import com.yonn2222.zapp.data.catalog.withoutSeries
import com.yonn2222.zapp.data.library.KeptTitle
import com.yonn2222.zapp.ui.collections.AddToCollectionPanel
import com.yonn2222.zapp.ui.collections.SaveButton
import com.yonn2222.zapp.ui.components.CatalogRowSection
import com.yonn2222.zapp.ui.components.GlassButton
import com.yonn2222.zapp.ui.components.GlassChip
import com.yonn2222.zapp.ui.components.LoadAhead
import com.yonn2222.zapp.ui.components.PrimaryButton
import com.yonn2222.zapp.ui.components.endOfList
import com.yonn2222.zapp.ui.components.expiryText
import com.yonn2222.zapp.ui.components.factsText
import com.yonn2222.zapp.ui.components.landscapeCover
import com.yonn2222.zapp.ui.components.panel.GlassPanel
import com.yonn2222.zapp.ui.components.panel.ItemAction
import com.yonn2222.zapp.ui.components.panel.PanelActions
import com.yonn2222.zapp.ui.components.panel.PanelText
import com.yonn2222.zapp.ui.components.panel.accessibilityActions
import com.yonn2222.zapp.ui.details.DetailsState
import com.yonn2222.zapp.ui.details.DetailsViewModel
import com.yonn2222.zapp.ui.details.NoEpisodes
import com.yonn2222.zapp.ui.details.PlayButton
import com.yonn2222.zapp.ui.details.SourceLine
import com.yonn2222.zapp.ui.details.channelsOf
import com.yonn2222.zapp.ui.details.episodeActions
import com.yonn2222.zapp.ui.details.hasSeveralSources
import com.yonn2222.zapp.ui.details.loadingErrorText
import com.yonn2222.zapp.ui.download.DownloadIconButton
import com.yonn2222.zapp.ui.download.DownloadOffer
import com.yonn2222.zapp.ui.download.DownloadViewModel
import com.yonn2222.zapp.ui.download.NoDownloadText
import com.yonn2222.zapp.ui.download.downloadStatusText
import org.koin.compose.koinInject

/**
 * Series or video with its picture behind the whole page.
 *
 * @param morePages see [LoadAhead], null if all episodes of the season are loaded
 */
@Composable
fun TelevisionDetails(
	state: DetailsState,
	morePages: Any?,
	viewModel: DetailsViewModel,
	downloadViewModel: DownloadViewModel,
	onPlayClick: (CatalogItem) -> Unit,
	onItemClick: (CatalogItem) -> Unit,
	channelTable: ChannelTable = koinInject()
) {
	val info = stageInfo(state.item, expiryText(state.availableUntil))
	val errorText = loadingErrorText(state)
	// the play button is the first one, but it is not ready before
	val isReady = !state.isLoading && (state.nextEpisode != null || !state.isLoadingEpisodes)

	StagePage(
		start = if (errorText == null) info else info.copy(text = errorText),
		buttons = {
			if (isReady) {
				if (errorText == null) {
					PlayButton(state, onPlayClick)
				} else {
					PrimaryButton(stringResource(R.string.try_again), R.drawable.lucide_rotate_cw, viewModel::load)
				}
				DetailsButtons(state, channelTable, viewModel, downloadViewModel)
			}
		}
	) {
		if (!isReady) {
			return@StagePage
		}

		if (state.seasons.size > 1) {
			item(key = "seasons") { SeasonRow(state, viewModel::showSeason) }
		}
		state.season?.let { season ->
			item(key = "episodes") {
				// every season begins with its first episode
				key(season.title) {
					EpisodesRow(state, season, morePages, channelTable, viewModel, downloadViewModel, onPlayClick)
				}
			}
		}
		if (state.related.isNotEmpty()) {
			item(key = "related") {
				val row = JoinedRow(null, stringResource(R.string.more_like_this), state.related, parts = emptyList())
				CatalogRowSection(row, onItemClick, onShowAllClick = null)
			}
		}
	}
}

/** Everything beside the play button, in the same line. */
@Composable
private fun DetailsButtons(
	state: DetailsState,
	channelTable: ChannelTable,
	viewModel: DetailsViewModel,
	downloadViewModel: DownloadViewModel
) {
	val downloads by downloadViewModel.downloads.collectAsStateWithLifecycle()
	val videoToPlay = state.nextEpisode?.shown?.item ?: state.item
	val isDownloaded = state.playIds.any { it in downloads }
	val offer = if (BuildConfig.DOWNLOADS_ENABLED) state.downloadOffer else DownloadOffer.None
	var isChoosingCollection by rememberSaveable { mutableStateOf(false) }
	var isTextOpen by rememberSaveable { mutableStateOf(false) }

	SaveButton(state.isSaved, viewModel::toggleSaved, onChooseCollection = { isChoosingCollection = true })

	if (isDownloaded || offer == DownloadOffer.Allowed || offer == DownloadOffer.Loading) {
		DownloadIconButton(videoToPlay, downloadViewModel, state.playIds, isEnabled = isDownloaded || offer == DownloadOffer.Allowed)
	}
	state.item.description?.let {
		GlassButton(stringResource(R.string.more_info), icon = null, onClick = { isTextOpen = true })
	}
	if (state.offers.size > 1) {
		SourceLine(state, channelTable, viewModel::chooseSource)
	}
	// at the end, so it only takes the space the buttons leave
	if (!isDownloaded && offer == DownloadOffer.Refused) {
		NoDownloadText(Modifier.padding(start = 8.dp))
	}

	if (isChoosingCollection) {
		AddToCollectionPanel(KeptTitle.of(state.item), onDismiss = { isChoosingCollection = false })
	}
	if (isTextOpen) {
		GlassPanel(state.item.title, onDismiss = { isTextOpen = false }) {
			PanelText(factsText(state.item))
			PanelText(state.item.description.orEmpty())
		}
	}
}

@Composable
private fun SeasonRow(state: DetailsState, onSeasonPick: (String) -> Unit) {
	TelevisionRow(stringResource(R.string.choose_season), rememberLazyListState()) {
		items(state.seasons, key = { it.title }) { season ->
			GlassChip(
				text = season.title,
				onClick = { onSeasonPick(season.title) },
				isSelected = season == state.season
			)
		}
	}
}

@Composable
private fun EpisodesRow(
	state: DetailsState,
	season: UnitedSeason,
	morePages: Any?,
	channelTable: ChannelTable,
	viewModel: DetailsViewModel,
	downloadViewModel: DownloadViewModel,
	onPlayClick: (CatalogItem) -> Unit
) {
	val downloads by downloadViewModel.downloads.collectAsStateWithLifecycle()
	val listState = rememberLazyListState()
	val showsChannel = hasSeveralSources(season)

	LoadAhead(listState, morePages, viewModel::loadMoreEpisodes)

	TelevisionRow(if (state.seasons.size > 1) season.title else stringResource(R.string.episodes), listState) {
		items(season.episodes, key = { it.shown.item.libraryId }) { episode ->
			val item = episode.shown.item
			val download = episode.libraryIds.firstNotNullOfOrNull { downloads[it] }
			val isBlocked = episode.isBlocked && download?.downloadedFile == null
			val downloadAction = ItemAction(R.string.download, R.drawable.lucide_download) { downloadViewModel.open(item) }
				// an existing download can always be managed
				.takeIf { download != null || !isBlocked && BuildConfig.DOWNLOADS_ENABLED }

			EpisodeCard(
				state = state,
				episode = episode,
				isBlocked = isBlocked,
				channels = channelsOf(episode, channelTable).takeIf { showsChannel },
				downloadState = download?.let { downloadStatusText(it) },
				actions = listOfNotNull(downloadAction) +
					episodeActions(state, season, episode, viewModel::markWatched, viewModel::markUnwatched),
				onPlayClick = onPlayClick
			)
		}
		endOfList(state.isLoadingEpisodes, state.haveEpisodesFailed, onRetryClick = viewModel::loadMoreEpisodes)
		if (season.episodes.isEmpty() && !state.isLoadingEpisodes && !state.haveEpisodesFailed) {
			item { NoEpisodes() }
		}
	}
}

@Composable
private fun EpisodeCard(
	state: DetailsState,
	episode: UnitedEpisode,
	isBlocked: Boolean,
	channels: String?,
	downloadState: String?,
	actions: List<ItemAction>,
	onPlayClick: (CatalogItem) -> Unit
) {
	val item = episode.shown.item
	val title = listOfNotNull(episode.number?.let { "$it." }, item.title.withoutSeries(state.item.title)).joinToString(" ")
	val facts = if (isBlocked) {
		stringResource(R.string.geo_blocked)
	} else {
		val minutes = item.durationSeconds?.let { stringResource(R.string.minutes, it / 60) }
		listOfNotNull(downloadState, minutes, expiryText(episode.availableUntil), channels).joinToString(", ")
	}
	var isOpen by rememberSaveable { mutableStateOf(false) }

	TelevisionCard(
		info = StageInfo(title, facts, item.description, item.landscapeImageUrl ?: state.item.landscapeCover),
		// the focus can stay on it, so its text tells why it can not be played
		onClick = { if (!isBlocked) onPlayClick(item) },
		modifier = Modifier.accessibilityActions(actions),
		progress = state.lastStarted(episode.libraryIds)?.progress,
		onLongClick = { isOpen = true }
	)

	if (isOpen) {
		GlassPanel(item.title, onDismiss = { isOpen = false }) {
			PanelActions(actions, onDone = { isOpen = false })
		}
	}
}

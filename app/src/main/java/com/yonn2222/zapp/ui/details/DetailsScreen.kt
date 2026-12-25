package com.yonn2222.zapp.ui.details

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.yonn2222.zapp.R
import com.yonn2222.zapp.data.catalog.CatalogItem
import com.yonn2222.zapp.data.catalog.CatalogItemKind
import com.yonn2222.zapp.data.catalog.ChannelTable
import com.yonn2222.zapp.data.catalog.GeoBlockedException
import com.yonn2222.zapp.data.catalog.JoinedRow
import com.yonn2222.zapp.data.follow.FollowRepository
import com.yonn2222.zapp.ui.components.CatalogRowSection
import com.yonn2222.zapp.ui.components.FocusArea
import com.yonn2222.zapp.ui.components.GlassButton
import com.yonn2222.zapp.ui.components.LargeTitle
import com.yonn2222.zapp.ui.components.LoadAhead
import com.yonn2222.zapp.ui.components.PrimaryButton
import com.yonn2222.zapp.ui.components.bottomBarSpace
import com.yonn2222.zapp.ui.components.expiryText
import com.yonn2222.zapp.ui.components.factsText
import com.yonn2222.zapp.ui.components.headerSpace
import com.yonn2222.zapp.ui.components.playbackErrorText
import com.yonn2222.zapp.ui.components.statusBarShade
import com.yonn2222.zapp.ui.download.DownloadButton
import com.yonn2222.zapp.ui.download.DownloadPanels
import com.yonn2222.zapp.ui.download.DownloadViewModel
import com.yonn2222.zapp.ui.television.TelevisionDetails
import com.yonn2222.zapp.ui.theme.KinoColors
import com.yonn2222.zapp.ui.theme.KinoSpacing
import com.yonn2222.zapp.ui.theme.KinoType
import com.yonn2222.zapp.ui.theme.isTelevision
import org.koin.androidx.compose.koinViewModel
import org.koin.compose.koinInject
import org.koin.core.parameter.parametersOf

/** Page of a series with its episodes or of a single video. */
@Composable
fun DetailsScreen(
	item: CatalogItem,
	onPlayClick: (CatalogItem) -> Unit,
	onItemClick: (CatalogItem) -> Unit,
	onBackClick: () -> Unit,
	viewModel: DetailsViewModel = koinViewModel(key = item.libraryId) { parametersOf(item) },
	downloadViewModel: DownloadViewModel = koinViewModel()
) {
	val state by viewModel.state.collectAsStateWithLifecycle()

	val listState = rememberLazyListState()

	val channelTable: ChannelTable = koinInject()
	// changes with every page that was added
	val morePages = state.season?.let { season ->
		season.openParts
			// the first pages of a season are loaded without scrolling
			.filter { season.episodes.isNotEmpty() || it.season.pages.isNotEmpty() }
			.joinToString { "${it.series.libraryId}${it.season.pages.size}" }
			.ifEmpty { null }
	}

	if (isTelevision()) {
		TelevisionDetails(state, morePages, viewModel, downloadViewModel, onPlayClick, onItemClick)
		DownloadPanels(downloadViewModel)
		return
	}

	LoadAhead(listState, morePages, viewModel::loadMoreEpisodes)

	FocusArea(top = headerSpace()) {
		LazyColumn(Modifier.fillMaxSize().statusBarShade(), listState, contentPadding = PaddingValues(bottom = bottomBarSpace())) {
			item { DetailsHero(state.item.landscapeImageUrl ?: state.item.portraitImageUrl, onBackClick) }

			item {
				Column(
					Modifier
						.padding(horizontal = KinoSpacing.PageMargin)
						// long lines and buttons are hard to use on wide screens
						.widthIn(max = 600.dp)
				) {
					LargeTitle(
						text = state.item.title,
						style = KinoType.Title,
						modifier = Modifier
							.padding(top = 6.dp)
							.semantics(mergeDescendants = true) { heading() }
					)
					Facts(state.item)
					SourceLine(state, channelTable, viewModel::chooseSource)
					expiryText(state.availableUntil)?.let {
						Text(it, Modifier.padding(top = 6.dp), style = KinoType.Meta)
					}
					PlayButton(
						state = state,
						onPlayClick = onPlayClick,
						modifier = Modifier
							.fillMaxWidth()
							.padding(top = 16.dp)
					)
					LoadingError(state, onRetryClick = viewModel::load)
					val videoToPlay = state.nextEpisode?.shown?.item ?: item
					DownloadButton(
						libraryIds = state.playIds,
						offer = state.downloadOffer,
						viewModel = downloadViewModel,
						onClick = { downloadViewModel.open(videoToPlay) },
						modifier = Modifier.padding(top = 10.dp)
					)
					state.item.description?.let { Synopsis(it) }
					DetailsActions(state, viewModel::toggleSaved, viewModel::markWatched, viewModel::markUnwatched)
				}
			}

			if (state.item.kind == CatalogItemKind.Series) {
				episodeItems(
					state = state,
					channelTable = channelTable,
					downloadViewModel = downloadViewModel,
					onSeasonPick = viewModel::showSeason,
					onLoadMore = viewModel::loadMoreEpisodes,
					onPlayClick = onPlayClick,
					onMarkWatched = viewModel::markWatched,
					onMarkUnwatched = viewModel::markUnwatched
				)
			}

			if (state.related.isNotEmpty()) {
				item {
					val row = JoinedRow(null, stringResource(R.string.more_like_this), state.related, parts = emptyList())
					CatalogRowSection(row, onItemClick, onShowAllClick = null)
				}
			}
		}
	}

	DownloadPanels(downloadViewModel)
}

/** With a small bell beside them if the series is followed. */
@Composable
private fun Facts(item: CatalogItem, followRepository: FollowRepository = koinInject()) {
	val followedSeries by followRepository.series.collectAsStateWithLifecycle()

	Row(
		modifier = Modifier.padding(top = 6.dp),
		horizontalArrangement = Arrangement.spacedBy(8.dp),
		verticalAlignment = Alignment.CenterVertically
	) {
		Text(
			text = factsText(item, withChannel = false),
			modifier = Modifier.weight(1f, fill = false),
			color = KinoColors.TextSecondary,
			style = KinoType.Facts
		)
		if (followedSeries.any { it.item.libraryId == item.libraryId }) {
			Icon(
				painter = painterResource(R.drawable.lucide_bell_ring),
				contentDescription = stringResource(R.string.series_followed),
				modifier = Modifier.size(16.dp),
				tint = KinoColors.TextSecondary
			)
		}
	}
}

@Composable
fun PlayButton(state: DetailsState, onPlayClick: (CatalogItem) -> Unit, modifier: Modifier = Modifier) {
	val nextEpisode = state.nextEpisode
	val itemToPlay = nextEpisode?.shown?.item ?: state.item
	val isStarted = state.lastStarted(state.playIds)?.isFinished == false
	val number = nextEpisode?.number
	val isReady = if (state.item.kind == CatalogItemKind.Series) {
		nextEpisode != null && !nextEpisode.isBlocked
	} else {
		state.isDownloaded || (!state.isLoading && state.error == null)
	}

	val text = when {
		number != null && isStarted -> stringResource(R.string.continue_episode, number)
		number != null -> stringResource(R.string.play_episode, number)
		isStarted -> stringResource(R.string.continue_watching)
		else -> stringResource(R.string.play)
	}

	PrimaryButton(
		text = text,
		icon = R.drawable.lucide_play,
		onClick = { onPlayClick(itemToPlay) },
		modifier = modifier,
		isEnabled = isReady
	)
}

/** Says why the page is incomplete, null for videos that can be played from the device. */
@Composable
fun loadingErrorText(state: DetailsState): String? {
	val error = state.error ?: GeoBlockedException().takeIf { state.nextEpisode?.isBlocked == true }

	return when {
		error == null || state.isDownloaded -> null
		// the list of episodes says the same and also offers to try again
		state.haveEpisodesFailed -> null
		state.item.kind == CatalogItemKind.Series && error !is GeoBlockedException -> stringResource(R.string.catalog_unavailable)
		else -> playbackErrorText(error)
	}
}

@Composable
private fun LoadingError(state: DetailsState, onRetryClick: () -> Unit) {
	val text = loadingErrorText(state) ?: return

	Text(
		text = text,
		modifier = Modifier.padding(top = 10.dp),
		color = KinoColors.TextSecondary,
		style = KinoType.Meta
	)
	GlassButton(
		text = stringResource(R.string.try_again),
		icon = R.drawable.lucide_rotate_cw,
		onClick = onRetryClick,
		modifier = Modifier
			.fillMaxWidth()
			.padding(top = 10.dp)
	)
}

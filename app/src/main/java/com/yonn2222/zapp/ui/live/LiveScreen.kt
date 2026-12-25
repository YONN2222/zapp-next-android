package com.yonn2222.zapp.ui.live

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import com.yonn2222.zapp.R
import com.yonn2222.zapp.data.live.channels.ChannelModel
import com.yonn2222.zapp.data.settings.AppSettings
import com.yonn2222.zapp.data.settings.LiveFilter
import com.yonn2222.zapp.data.settings.LiveView
import com.yonn2222.zapp.player.PlayerActivity
import com.yonn2222.zapp.ui.components.ChannelRow
import com.yonn2222.zapp.ui.components.GlassChip
import com.yonn2222.zapp.ui.components.GlassIconButton
import com.yonn2222.zapp.ui.components.HeaderPage
import com.yonn2222.zapp.ui.program.ProgramButton
import com.yonn2222.zapp.ui.settings.liveFilterText
import com.yonn2222.zapp.ui.television.TelevisionLive
import com.yonn2222.zapp.ui.television.showsOnStage
import com.yonn2222.zapp.ui.theme.KinoColors
import com.yonn2222.zapp.ui.theme.KinoSpacing
import com.yonn2222.zapp.ui.theme.KinoType
import com.yonn2222.zapp.ui.theme.isTelevision
import org.koin.androidx.compose.koinViewModel
import org.koin.compose.koinInject

/** What is on now, as cards or as a list. */
@Composable
fun LiveScreen(onProgramClick: () -> Unit, onCustomizeClick: () -> Unit, settings: AppSettings = koinInject()) {
	val viewModel: LiveViewModel = koinViewModel()
	val channels by viewModel.channels.collectAsStateWithLifecycle()
	val allChannels by viewModel.allChannels.collectAsStateWithLifecycle()
	val filter by viewModel.filter.collectAsStateWithLifecycle()
	val view by settings.liveView.value.collectAsStateWithLifecycle()
	var openChannelId by rememberSaveable { mutableStateOf<String?>(null) }
	val play = playChannel()
	val layout = liveGridLayout()

	UpdatePrograms(viewModel)

	val openPanel = { channel: ChannelModel -> openChannelId = channel.id }
	val pageButtons = @Composable {
		ProgramButton(onProgramClick)
		if (!settings.isKids) {
			GlassIconButton(
				icon = R.drawable.lucide_sliders_horizontal,
				contentDescription = stringResource(R.string.customize_channels),
				onClick = onCustomizeClick
			)
		}
	}

	if (isTelevision()) {
		TelevisionLive(
			channels = channels,
			isList = view == LiveView.List,
			onChannelClick = play,
			onMoreClick = openPanel,
			actions = {
				if (!settings.isKids) FilterChips(filter, onFilterClick = viewModel::show)
				pageButtons()
			},
			emptyText = { EmptyText(filter) }
		)
	} else HeaderPage(
		title = stringResource(R.string.nav_live),
		action = { Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { pageButtons() } }
	) {
		if (!settings.isKids) {
			item {
				FilterChips(
					filter = filter,
					onFilterClick = viewModel::show,
					modifier = Modifier
						.horizontalScroll(rememberScrollState())
						.padding(horizontal = KinoSpacing.PageMargin)
						.padding(bottom = 8.dp)
				)
			}
		}

		val shownChannels = channels ?: return@HeaderPage

		when {
			shownChannels.isEmpty() -> item { EmptyText(filter) }
			view == LiveView.List -> items(shownChannels, key = { it.channel.id }) {
				ChannelListRow(it, onClick = { play(it.channel) }, onLongClick = { openPanel(it.channel) })
			}
			else -> liveCards(shownChannels, layout, play, openPanel)
		}
	}

	// also one that has just left the favourites
	allChannels?.find { it.channel.id == openChannelId }?.let { channel ->
		ChannelPanel(
			liveChannel = channel,
			viewModel = viewModel,
			onRegionClick = { region ->
				viewModel.chooseRegion(region)
				openChannelId = region.id
			},
			onDismiss = { openChannelId = null }
		)
	}
}

/** Loads the programme every minute while the page is visible. */
@Composable
fun UpdatePrograms(viewModel: LiveViewModel) {
	val lifecycleOwner = LocalLifecycleOwner.current

	LaunchedEffect(viewModel, lifecycleOwner) {
		lifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) { viewModel.keepProgramsUpToDate() }
	}
}

@Composable
fun playChannel(): (ChannelModel) -> Unit {
	val context = LocalContext.current
	return { channel -> context.startActivity(PlayerActivity.getChannelIntent(context, channel.id)) }
}

@Composable
private fun FilterChips(filter: LiveFilter, onFilterClick: (LiveFilter) -> Unit, modifier: Modifier = Modifier) {
	Row(
		modifier = modifier,
		horizontalArrangement = Arrangement.spacedBy(8.dp)
	) {
		LiveFilter.entries.forEach { entry ->
			GlassChip(
				text = stringResource(liveFilterText(entry)),
				onClick = { onFilterClick(entry) },
				isSelected = entry == filter
			)
		}
	}
}

@Composable
fun ChannelListRow(liveChannel: LiveChannel, onClick: () -> Unit, onLongClick: () -> Unit) {
	val show = liveChannel.program?.current

	ChannelRow(
		channelName = liveChannel.channel.name,
		logo = liveChannel.channel.drawableId,
		showTitle = show?.title,
		endTime = show?.end?.let { formatTime(it) },
		progress = show?.progressAt(liveChannel.now),
		onClick = onClick,
		modifier = Modifier
			.showsOnStage(stageInfo(liveChannel))
			.padding(horizontal = KinoSpacing.PageMargin, vertical = 12.dp),
		onLongClick = onLongClick
	)
}

@Composable
private fun EmptyText(filter: LiveFilter) {
	Text(
		text = stringResource(if (filter == LiveFilter.Favorites) R.string.no_favorites else R.string.all_hidden),
		modifier = Modifier
			.fillMaxWidth()
			.padding(horizontal = 32.dp)
			.padding(top = 48.dp),
		color = KinoColors.TextSecondary,
		style = KinoType.Facts,
		textAlign = TextAlign.Center
	)
}

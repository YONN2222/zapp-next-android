package com.yonn2222.zapp.ui.details

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.yonn2222.zapp.R
import com.yonn2222.zapp.data.catalog.CatalogItem
import com.yonn2222.zapp.data.catalog.CatalogItemKind
import com.yonn2222.zapp.data.follow.FollowRepository
import com.yonn2222.zapp.data.follow.NewEpisodesWorker
import com.yonn2222.zapp.data.library.KeptTitle
import com.yonn2222.zapp.data.personal.daysLeft
import com.yonn2222.zapp.data.settings.AppSettings
import com.yonn2222.zapp.ui.collections.AddToCollectionPanel
import com.yonn2222.zapp.ui.collections.SaveButton
import com.yonn2222.zapp.ui.components.GlassIconButton
import com.yonn2222.zapp.ui.components.NotificationHint
import com.yonn2222.zapp.ui.components.panel.GlassPanel
import com.yonn2222.zapp.ui.components.panel.ItemAction
import com.yonn2222.zapp.ui.components.panel.PanelActions
import com.yonn2222.zapp.ui.components.rememberNotificationRequest
import com.yonn2222.zapp.ui.theme.KinoSpacing
import com.yonn2222.zapp.util.IntentHelper
import kotlin.time.Duration
import org.koin.compose.koinInject

/**
 * The two small buttons below the text: "Merken", whose long press opens the collections, and three
 * dots with everything else.
 *
 * @param moreActions what the panel offers besides the collections
 */
@Composable
fun SmallActions(title: KeptTitle, isSaved: Boolean, onToggleSaved: () -> Unit, moreActions: List<ItemAction>) {
	var isChoosingCollection by rememberSaveable { mutableStateOf(false) }
	var isMoreOpen by rememberSaveable { mutableStateOf(false) }

	Row(
		modifier = Modifier.padding(top = 14.dp, bottom = 16.dp),
		horizontalArrangement = Arrangement.spacedBy(KinoSpacing.BetweenItems),
		verticalAlignment = Alignment.CenterVertically
	) {
		SaveButton(isSaved, onToggleSaved, onChooseCollection = { isChoosingCollection = true })
		GlassIconButton(R.drawable.lucide_ellipsis, stringResource(R.string.more), onClick = { isMoreOpen = true })
	}

	if (isMoreOpen) {
		GlassPanel(stringResource(R.string.more), onDismiss = { isMoreOpen = false }) {
			val collections = ItemAction(R.string.add_to_collection, R.drawable.lucide_plus) { isChoosingCollection = true }
			PanelActions(listOf(collections) + moreActions, onDone = { isMoreOpen = false })
		}
	}
	if (isChoosingCollection) {
		AddToCollectionPanel(title, onDismiss = { isChoosingCollection = false })
	}
}

/** Televisions have neither notifications nor apps to share with, they have their own buttons. */
@Composable
fun DetailsActions(
	state: DetailsState,
	onToggleSaved: () -> Unit,
	onMarkWatched: (List<CatalogItem>) -> Unit,
	onMarkUnwatched: (List<String>) -> Unit,
	settings: AppSettings = koinInject(),
	followRepository: FollowRepository = koinInject()
) {
	val context = LocalContext.current
	val item = state.item
	val websiteUrl = state.websiteUrl
	val followedSeries by followRepository.series.collectAsState()
	val isFollowed = followedSeries.any { it.item.libraryId == item.libraryId }
	val requestNotifications = rememberNotificationRequest()
	var isFollowHintOpen by rememberSaveable { mutableStateOf(false) }

	val follow = ItemAction(
		text = if (isFollowed) R.string.following else R.string.follow_series,
		icon = if (isFollowed) R.drawable.lucide_bell_ring else R.drawable.lucide_bell
	) {
		followRepository.toggle(item)
		if (!isFollowed) {
			NewEpisodesWorker.start(context, delay = Duration.ZERO)
			isFollowHintOpen = true
			requestNotifications()
		}
	}
	val share = websiteUrl?.let {
		ItemAction(R.string.share, R.drawable.lucide_share_2) { IntentHelper.shareLink(context, it, item.title) }
	}
	// by hand, for the film or for all episodes on the page
	val episodes = state.season?.episodes.orEmpty().map { it.shown.item }
	val markWatched = when {
		item.kind == CatalogItemKind.Series -> ItemAction(R.string.mark_season_watched, R.drawable.lucide_eye) {
			onMarkWatched(episodes)
		}.takeIf { episodes.isNotEmpty() }
		state.lastStarted(state.playIds)?.isFinished == true -> ItemAction(R.string.mark_unwatched, R.drawable.lucide_eye_off) {
			onMarkUnwatched(state.playIds)
		}
		else -> ItemAction(R.string.mark_watched, R.drawable.lucide_eye) { onMarkWatched(listOf(item)) }
	}

	SmallActions(
		title = KeptTitle.of(item),
		isSaved = state.isSaved,
		onToggleSaved = {
			// saving something that ends soon is a good moment to ask for the permission
			if (!state.isSaved && daysLeft(item.availableUntil) != null) requestNotifications()
			onToggleSaved()
		},
		moreActions = listOfNotNull(
			follow.takeIf { item.kind == CatalogItemKind.Series },
			share.takeIf { !settings.isKids },
			markWatched
		)
	)

	if (isFollowHintOpen) {
		GlassPanel(stringResource(R.string.series_followed), onDismiss = { isFollowHintOpen = false }) {
			NotificationHint(stringResource(R.string.follow_series_hint))
		}
	}
}

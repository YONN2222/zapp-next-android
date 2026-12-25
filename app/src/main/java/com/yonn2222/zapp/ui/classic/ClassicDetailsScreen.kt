package com.yonn2222.zapp.ui.classic

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.yonn2222.zapp.R
import com.yonn2222.zapp.data.library.KeptTitle
import com.yonn2222.zapp.data.library.MediathekShow
import com.yonn2222.zapp.data.library.PersistedMediathekShow
import com.yonn2222.zapp.data.settings.ClassicFact
import com.yonn2222.zapp.ui.components.BackButton
import com.yonn2222.zapp.ui.components.PrimaryButton
import com.yonn2222.zapp.ui.components.bottomBarSpace
import com.yonn2222.zapp.ui.components.panel.GlassPanel
import com.yonn2222.zapp.ui.components.panel.ItemAction
import com.yonn2222.zapp.ui.components.panel.PanelAction
import com.yonn2222.zapp.ui.components.statusBarShade
import com.yonn2222.zapp.ui.details.DetailsHero
import com.yonn2222.zapp.ui.details.SmallActions
import com.yonn2222.zapp.ui.download.DownloadButton
import com.yonn2222.zapp.ui.download.DownloadOffer
import com.yonn2222.zapp.ui.download.DownloadPanels
import com.yonn2222.zapp.ui.download.DownloadViewModel
import com.yonn2222.zapp.ui.theme.KinoColors
import com.yonn2222.zapp.ui.theme.KinoSpacing
import com.yonn2222.zapp.ui.theme.KinoType
import com.yonn2222.zapp.util.IntentHelper
import org.koin.androidx.compose.koinViewModel
import org.koin.core.parameter.parametersOf

/** Page of a show of the classic mode, which has no series and no episodes. */
@Composable
fun ClassicDetailsScreen(
	show: MediathekShow,
	onPlayClick: (PersistedMediathekShow) -> Unit,
	onBackClick: () -> Unit,
	viewModel: ClassicDetailsViewModel = koinViewModel(key = show.apiId) { parametersOf(show) },
	downloadViewModel: DownloadViewModel = koinViewModel()
) {
	val savedShow by viewModel.savedShow.collectAsStateWithLifecycle()
	val imageUrl = showImageUrl(show)

	Column(
		Modifier
			.fillMaxSize()
			.statusBarShade()
			.verticalScroll(rememberScrollState())
			.padding(bottom = bottomBarSpace())
	) {
		if (imageUrl == null) {
			BackButton(
				onBackClick,
				Modifier
					.statusBarsPadding()
					.padding(start = KinoSpacing.PageMargin - 10.dp, top = 8.dp)
			)
		} else {
			DetailsHero(imageUrl, onBackClick)
		}

		Column(
			Modifier
				.padding(horizontal = KinoSpacing.PageMargin)
				// long lines and buttons are hard to use on wide screens
				.widthIn(max = 600.dp)
		) {
			ShowTexts(show)
			PrimaryButton(
				text = stringResource(if (savedShow.isStarted) R.string.continue_watching else R.string.play),
				icon = R.drawable.lucide_play,
				onClick = { viewModel.saveToLibrary(onPlayClick) },
				modifier = Modifier
					.fillMaxWidth()
					.padding(top = 16.dp)
			)
			DownloadButton(
				libraryIds = listOf(show.apiId),
				offer = DownloadOffer.of(listOf(show)),
				viewModel = downloadViewModel,
				onClick = { downloadViewModel.open(show) },
				modifier = Modifier.padding(top = 10.dp)
			)
			show.description?.let { Text(it, Modifier.padding(top = 16.dp), style = KinoType.Body) }
			ShowActions(show, savedShow, viewModel)
		}
	}

	DownloadPanels(downloadViewModel)
}

private val PersistedMediathekShow?.isStarted: Boolean
	get() = this != null && playbackPosition > 0 && !isFinished

@Composable
private fun ShowTexts(show: MediathekShow) {
	val facts = listOfNotNull(
		factsText(show, ClassicFact.entries.toSet()),
		if (show.hasSubtitle) stringResource(R.string.with_subtitles) else null
	)

	Text(
		text = show.title,
		modifier = Modifier
			.padding(top = 6.dp)
			.semantics { heading() },
		style = KinoType.WideHeroTitle
	)
	Text(
		text = facts.joinToString(", "),
		modifier = Modifier.padding(top = 6.dp),
		color = KinoColors.TextSecondary,
		style = KinoType.Facts
	)
}

@Composable
private fun ShowActions(show: MediathekShow, savedShow: PersistedMediathekShow?, viewModel: ClassicDetailsViewModel) {
	val context = LocalContext.current
	val isOnList by viewModel.isOnList.collectAsStateWithLifecycle()
	val isWatched = savedShow?.isFinished == true
	var isSharing by rememberSaveable { mutableStateOf(false) }

	val watched = ItemAction(
		text = if (isWatched) R.string.mark_unwatched else R.string.mark_watched,
		icon = if (isWatched) R.drawable.lucide_eye_off else R.drawable.lucide_eye,
		onClick = viewModel::toggleWatched
	)
	val share = ItemAction(R.string.share, R.drawable.lucide_share_2) { isSharing = true }
	val website = show.websiteUrl?.takeIf { it.isNotEmpty() }?.let { website ->
		ItemAction(R.string.show_website, R.drawable.lucide_external_link) { IntentHelper.openUrl(context, website) }
	}

	SmallActions(KeptTitle.of(show), isOnList, viewModel::toggleOnList, listOfNotNull(watched, share, website))

	if (isSharing) {
		SharePanel(show, onDismiss = { isSharing = false })
	}
}

@Composable
private fun SharePanel(show: MediathekShow, onDismiss: () -> Unit) {
	val context = LocalContext.current

	GlassPanel(stringResource(R.string.share), onDismiss) {
		PanelAction(
			text = stringResource(R.string.share_link),
			icon = R.drawable.lucide_share_2,
			onClick = {
				onDismiss()
				val link = show.websiteUrl?.takeIf { it.isNotEmpty() } ?: show.videoUrl
				IntentHelper.shareLink(context, link, "${show.topic} - ${show.title}")
			}
		)
		PanelAction(
			text = stringResource(R.string.play_in_other_app),
			icon = R.drawable.lucide_external_link,
			onClick = {
				onDismiss()
				show.playExternally(context)
			}
		)
	}
}

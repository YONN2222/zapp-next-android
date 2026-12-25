package com.yonn2222.zapp.ui.classic

import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.yonn2222.zapp.R
import com.yonn2222.zapp.data.library.KeptTitle
import com.yonn2222.zapp.data.library.MediathekShow
import com.yonn2222.zapp.data.library.PersistedMediathekShow
import com.yonn2222.zapp.data.search.MAX_POSITION
import com.yonn2222.zapp.data.settings.AppSettings
import com.yonn2222.zapp.ui.collections.AddToCollectionPanel
import com.yonn2222.zapp.ui.components.GlassIconButton
import com.yonn2222.zapp.ui.components.GlassTextField
import com.yonn2222.zapp.ui.components.HeaderPage
import com.yonn2222.zapp.ui.components.LoadAhead
import com.yonn2222.zapp.ui.components.endOfResults
import com.yonn2222.zapp.ui.search.FilterChips
import com.yonn2222.zapp.ui.search.HideKeyboardWhileScrolling
import com.yonn2222.zapp.ui.search.NoResults
import com.yonn2222.zapp.ui.search.SendQuery
import com.yonn2222.zapp.ui.search.mediathekChannels
import com.yonn2222.zapp.ui.search.rememberListState
import com.yonn2222.zapp.ui.theme.KinoColors
import com.yonn2222.zapp.ui.theme.KinoSpacing
import com.yonn2222.zapp.ui.theme.KinoType
import java.text.NumberFormat
import org.koin.androidx.compose.koinViewModel
import org.koin.compose.koinInject

/** The old way of using Zapp: the shows of all channels as one list that can be searched and filtered. */
@Composable
fun ClassicScreen(
	onShowClick: (MediathekShow) -> Unit,
	onPlayClick: (PersistedMediathekShow) -> Unit,
	onCustomizeClick: () -> Unit,
	/** Null as the search of the classic mode, which is a main page. */
	onBackClick: (() -> Unit)?,
	viewModel: ClassicViewModel = koinViewModel(),
	settings: AppSettings = koinInject()
) {
	val state by viewModel.session.state.collectAsStateWithLifecycle()
	val look by settings.classicLook.value.collectAsState()
	val tapAction by settings.classicTap.value.collectAsState()
	val facts = shownFacts(settings)

	val savedIds by viewModel.savedIds.collectAsStateWithLifecycle()
	// here and not in the row, which can scroll away while the panel is open
	var titleToAdd by remember { mutableStateOf<KeptTitle?>(null) }

	val text = rememberTextFieldState()
	val shows = state.results?.shows.orEmpty()
	val hasMore = state.results?.nextOffset != null
	val listState = rememberListState(state.request.toString())

	val openDetails = { show: MediathekShow ->
		viewModel.rememberSearch()
		onShowClick(show)
	}
	val play = { show: MediathekShow ->
		viewModel.rememberSearch()
		viewModel.saveToLibrary(show, onPlayClick)
	}

	SendQuery(text, viewModel.session)
	HideKeyboardWhileScrolling(listState)
	LoadAhead(listState, nextPage = shows.size.takeIf { hasMore }, viewModel.session::loadMore)

	HeaderPage(
		title = stringResource(if (onBackClick == null) R.string.nav_search else R.string.whole_mediathek_as_list),

		onBackClick = onBackClick,
		listState = listState,
		action = {
			GlassIconButton(
				icon = R.drawable.lucide_sliders_horizontal,
				contentDescription = stringResource(R.string.customize_classic),
				onClick = onCustomizeClick
			)
		},
		searchField = {
			GlassTextField(
				state = text,
				placeholder = stringResource(R.string.classic_prompt),
				onSubmit = viewModel::rememberSearch,
				icon = R.drawable.lucide_search,
				imeAction = ImeAction.Search
			)
		}
	) {
		item { FilterChips(state.request.filter, mediathekChannels, viewModel.session::changeFilter) }
		if (shows.isEmpty() && !state.isLoading && !state.hasFailed) {
			item { NoResults(state.request.query) }
		}
		state.results?.totalCount?.takeIf { it > 0 }?.let { count ->
			item { ResultCount(count) }
		}
		items(shows, key = { it.apiId }) { show ->
			ClassicRow(
				show = show,
				look = look,
				facts = facts,
				tapAction = tapAction,
				isSaved = KeptTitle.of(show).libraryId in savedIds,
				onDetailsClick = { openDetails(show) },
				onPlayClick = { play(show) },
				onSaveClick = { viewModel.toggleSaved(show) },
				onChooseCollection = { titleToAdd = KeptTitle.of(show) }
			)
		}
		endOfResults(state.isLoading, state.hasFailed, hasMore, viewModel.session::loadMore)
	}

	titleToAdd?.let { AddToCollectionPanel(it, onDismiss = { titleToAdd = null }) }
}

@Composable
private fun ResultCount(count: Int) {
	val number = NumberFormat.getInstance().format(count)

	Text(
		text = if (count >= MAX_POSITION) {
			stringResource(R.string.result_count_more, number)
		} else {
			pluralStringResource(R.plurals.result_count, count, number)
		},
		modifier = Modifier.padding(horizontal = KinoSpacing.PageMargin),
		color = KinoColors.TextSecondary,
		style = KinoType.Meta
	)
}

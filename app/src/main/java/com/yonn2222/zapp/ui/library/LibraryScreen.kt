package com.yonn2222.zapp.ui.library

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.yonn2222.zapp.R
import com.yonn2222.zapp.data.catalog.CatalogItem
import com.yonn2222.zapp.data.library.MediathekShow
import com.yonn2222.zapp.data.library.toCatalogItem
import com.yonn2222.zapp.data.settings.AppSettings
import com.yonn2222.zapp.ui.collections.CollectionViewModel
import com.yonn2222.zapp.ui.collections.CollectionsRow
import com.yonn2222.zapp.ui.components.HeaderPage
import com.yonn2222.zapp.ui.components.RowSection
import com.yonn2222.zapp.ui.components.cardGrid
import com.yonn2222.zapp.ui.components.itemsPerLine
import com.yonn2222.zapp.ui.components.panel.GlassPanel
import com.yonn2222.zapp.ui.components.panel.ItemAction
import com.yonn2222.zapp.ui.components.panel.PanelActions
import com.yonn2222.zapp.ui.components.panel.accessibilityActions
import com.yonn2222.zapp.ui.download.DownloadPanels
import com.yonn2222.zapp.ui.download.DownloadViewModel
import com.yonn2222.zapp.ui.settings.SettingRow
import com.yonn2222.zapp.ui.settings.SettingsButton
import com.yonn2222.zapp.ui.television.StagePage
import com.yonn2222.zapp.ui.theme.KinoColors
import com.yonn2222.zapp.ui.theme.KinoSpacing
import com.yonn2222.zapp.ui.theme.KinoType
import com.yonn2222.zapp.ui.theme.isTelevision
import org.koin.androidx.compose.koinViewModel
import org.koin.compose.koinInject

/** One row for every section that is not empty. */
@Composable
fun LibraryScreen(
	onItemClick: (CatalogItem) -> Unit,
	onPlayClick: (MediathekShow) -> Unit,
	onShowAllClick: (LibrarySection) -> Unit,
	onCollectionClick: (String) -> Unit,
	onHistoryClick: () -> Unit,
	onStatisticsClick: () -> Unit,
	onSettingsClick: () -> Unit,
	settings: AppSettings = koinInject()
) {
	val collectionViewModel: CollectionViewModel = koinViewModel()
	val collections by collectionViewModel.collections.collectAsStateWithLifecycle()

	LibraryPage(
		title = stringResource(R.string.nav_my_list),
		onItemClick = onItemClick,
		onPlayClick = onPlayClick,
		action = { if (!settings.isKids) SettingsButton(onSettingsClick) }
	) { entries, card ->
		val sections = entries.filterValues { it.isNotEmpty() }

		if (sections.isEmpty() && collections?.isEmpty() == true) {
			item { EmptyText(LibrarySection.Saved) }
		}

		val row: LazyListScope.(LibrarySection) -> Unit = { section ->
			sections[section]?.let { sectionEntries ->
				item(key = section) {
					val isPoster = showsPosters(sectionEntries)

					RowSection(
						title = stringResource(section.title),
						onShowAllClick = { onShowAllClick(section) }
							.takeIf { sectionEntries.size > itemsPerLine(isPoster) }
					) {
						items(sectionEntries, key = { it.id }) { entry -> card(entry, isPoster, Modifier) }
					}
				}
			}
		}

		// the collections stand between the list and the downloads
		row(LibrarySection.ContinueWatching)
		row(LibrarySection.Saved)
		item(key = "collections") { CollectionsRow(onCollectionClick) }
		row(LibrarySection.Downloads)

		item {
			Spacer(Modifier.height(KinoSpacing.AboveRow))
			SettingRow(stringResource(R.string.history), onHistoryClick)
			SettingRow(stringResource(R.string.statistics), onStatisticsClick)
		}
	}
}

/** Everything of one section. */
@Composable
fun LibrarySectionScreen(
	section: LibrarySection,
	onItemClick: (CatalogItem) -> Unit,
	onPlayClick: (MediathekShow) -> Unit,
	onBackClick: () -> Unit
) {
	val posterItemsPerLine = itemsPerLine(isPoster = true)
	val landscapeItemsPerLine = itemsPerLine(isPoster = false)

	LibraryPage(
		title = stringResource(section.title),
		onItemClick = onItemClick,
		onPlayClick = onPlayClick,
		onBackClick = onBackClick
	) { entries, card ->
		val sectionEntries = entries.getValue(section)
		val isPoster = showsPosters(sectionEntries)

		if (sectionEntries.isEmpty()) {
			item { EmptyText(section) }
		}

		cardGrid(
			items = sectionEntries,
			key = { it.id },
			isPoster = isPoster,
			itemsPerLine = if (isPoster) posterItemsPerLine else landscapeItemsPerLine
		) { entry, modifier -> card(entry, isPoster, modifier) }
	}
}

/** Cards that open or play when tapped and offer everything else after a long press. */
@Composable
private fun LibraryPage(
	title: String,
	onItemClick: (CatalogItem) -> Unit,
	onPlayClick: (MediathekShow) -> Unit,
	onBackClick: (() -> Unit)? = null,
	action: (@Composable () -> Unit)? = null,
	content: LazyListScope.(
		entries: Map<LibrarySection, List<LibraryEntry>>,
		card: @Composable (entry: LibraryEntry, isPoster: Boolean, modifier: Modifier) -> Unit
	) -> Unit
) {
	val viewModel: LibraryViewModel = koinViewModel()
	val downloadViewModel: DownloadViewModel = koinViewModel()
	val entries by viewModel.entries.collectAsStateWithLifecycle()
	var openEntry by remember { mutableStateOf<LibraryEntry?>(null) }

	val detailsAction = { show: MediathekShow ->
		listOfNotNull(
			show.toCatalogItem()?.let { item ->
				ItemAction(R.string.show_details, R.drawable.lucide_info) { onItemClick(item) }
			}
		)
	}

	val actions = { entry: LibraryEntry ->
		when (entry) {
			is LibraryEntry.Started -> detailsAction(entry.show.mediathekShow) +
				removeAction(R.string.remove_from_continue_watching) { viewModel.removeFromContinueWatching(entry) }

			is LibraryEntry.Saved, is LibraryEntry.SavedVideo ->
				listOf(removeAction(R.string.remove_from_my_list) { viewModel.removeSaved(entry) })

			is LibraryEntry.Download ->
				detailsAction(entry.show.mediathekShow) + downloadViewModel.actions(entry.show)
		}
	}

	val open = { entry: LibraryEntry ->
		when (entry) {
			is LibraryEntry.Started -> onPlayClick(entry.show.mediathekShow)
			is LibraryEntry.Saved -> onItemClick(entry.item)
			is LibraryEntry.SavedVideo -> onPlayClick(entry.show)
			is LibraryEntry.Download -> if (entry.show.downloadedFile != null) {
				onPlayClick(entry.show.mediathekShow)
			} else {
				downloadViewModel.manage(entry.id)
			}
		}
	}

	val rows: LazyListScope.() -> Unit = {
		entries?.let { loadedEntries ->
			content(loadedEntries) { entry, isPoster, modifier ->
				LibraryCard(
					entry = entry,
					isPoster = isPoster,
					onClick = { open(entry) },
					onLongClick = {
						if (entry is LibraryEntry.Download) {
							downloadViewModel.manage(entry.id)
						} else {
							openEntry = entry
						}
					},
					modifier = modifier.accessibilityActions(actions(entry))
				)
			}
		}
	}

	if (isTelevision() && onBackClick == null) {
		StagePage(start = null, rows = rows)
	} else {
		HeaderPage(title, onBackClick, action = action, content = rows)
	}

	openEntry?.let { entry ->
		GlassPanel(entry.title, onDismiss = { openEntry = null }) {
			PanelActions(actions(entry), onDone = { openEntry = null })
		}
	}

	DownloadPanels(downloadViewModel, moreActions = { detailsAction(it.mediathekShow) })
}

private fun removeAction(text: Int, onClick: () -> Unit) =
	ItemAction(text, R.drawable.lucide_trash_2, isDestructive = true, onClick)

private fun showsPosters(entries: List<LibraryEntry>): Boolean {
	return entries.all { it is LibraryEntry.Saved && it.item.portraitImageUrl != null }
}

@Composable
private fun EmptyText(section: LibrarySection) {
	Text(
		text = stringResource(section.emptyText),
		modifier = Modifier
			.fillMaxWidth()
			.padding(horizontal = 32.dp)
			.padding(top = 48.dp),
		color = KinoColors.TextSecondary,
		style = KinoType.Facts,
		textAlign = TextAlign.Center
	)
}

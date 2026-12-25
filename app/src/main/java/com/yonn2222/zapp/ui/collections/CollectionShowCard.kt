package com.yonn2222.zapp.ui.collections

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import com.yonn2222.zapp.R
import com.yonn2222.zapp.data.catalog.CatalogItem
import com.yonn2222.zapp.data.collections.CollectionOrder
import com.yonn2222.zapp.data.collections.CollectionShow
import com.yonn2222.zapp.data.collections.OwnCollection
import com.yonn2222.zapp.data.collections.title
import com.yonn2222.zapp.data.library.MediathekShow
import com.yonn2222.zapp.ui.components.panel.GlassPanel
import com.yonn2222.zapp.ui.components.panel.ItemAction
import com.yonn2222.zapp.ui.components.panel.PanelActions
import com.yonn2222.zapp.ui.components.panel.accessibilityActions
import com.yonn2222.zapp.ui.library.LibraryCard
import com.yonn2222.zapp.ui.library.LibraryEntry
import org.koin.androidx.compose.koinViewModel

/** A title of a collection. Everything but opening is offered after a long press. */
@Composable
fun CollectionShowCard(
	show: CollectionShow,
	collection: OwnCollection,
	onItemClick: (CatalogItem) -> Unit,
	onPlayClick: (MediathekShow) -> Unit,
	modifier: Modifier = Modifier
) {
	val viewModel: CollectionViewModel = koinViewModel()
	var isOpen by rememberSaveable { mutableStateOf(false) }
	val entry = show.item?.let(LibraryEntry::Saved) ?: show.show?.let(LibraryEntry::SavedVideo) ?: return

	val move = { step: Int -> viewModel.move(show.libraryId, collection.id, step) }
	val actions = buildList {
		if (collection.sortOrder == CollectionOrder.Manual) {
			add(ItemAction(R.string.move_earlier, R.drawable.lucide_arrow_left) { move(-1) })
			add(ItemAction(R.string.move_later, R.drawable.lucide_arrow_right) { move(1) })
		}
		add(
			ItemAction(R.string.remove_from_collection, R.drawable.lucide_trash_2, isDestructive = true) {
				viewModel.toggle(show.title, collection.id)
			}
		)
	}

	LibraryCard(
		entry = entry,
		isPoster = false,
		onClick = {
			when (entry) {
				is LibraryEntry.Saved -> onItemClick(entry.item)
				is LibraryEntry.SavedVideo -> onPlayClick(entry.show)
				else -> Unit
			}
		},
		onLongClick = { isOpen = true },
		modifier = modifier.accessibilityActions(actions)
	)

	if (isOpen) {
		GlassPanel(entry.title, onDismiss = { isOpen = false }) {
			PanelActions(actions, onDone = { isOpen = false })
		}
	}
}

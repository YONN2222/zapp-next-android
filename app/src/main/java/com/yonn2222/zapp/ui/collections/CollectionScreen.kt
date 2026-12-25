package com.yonn2222.zapp.ui.collections

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.yonn2222.zapp.R
import com.yonn2222.zapp.data.catalog.CatalogItem
import com.yonn2222.zapp.data.collections.CollectionOrder
import com.yonn2222.zapp.data.collections.OwnCollection
import com.yonn2222.zapp.data.library.MediathekShow
import com.yonn2222.zapp.ui.components.GlassIconButton
import com.yonn2222.zapp.ui.components.HeaderPage
import com.yonn2222.zapp.ui.components.cardGrid
import com.yonn2222.zapp.ui.components.itemsPerLine
import com.yonn2222.zapp.ui.components.panel.ConfirmPanel
import com.yonn2222.zapp.ui.components.panel.GlassPanel
import com.yonn2222.zapp.ui.components.panel.NameForm
import com.yonn2222.zapp.ui.components.panel.PanelAction
import com.yonn2222.zapp.ui.components.panel.PanelChoice
import com.yonn2222.zapp.ui.theme.KinoColors
import com.yonn2222.zapp.ui.theme.KinoType
import org.koin.androidx.compose.koinViewModel

/** Everything of one collection, with its order, name and removal. */
@Composable
fun CollectionScreen(
	id: String,
	onItemClick: (CatalogItem) -> Unit,
	onPlayClick: (MediathekShow) -> Unit,
	onBackClick: () -> Unit
) {
	val viewModel: CollectionViewModel = koinViewModel()
	val collections by viewModel.collections.collectAsStateWithLifecycle()
	val collection = collections?.find { it.id == id }
	var isSorting by rememberSaveable { mutableStateOf(false) }
	var isEditing by rememberSaveable { mutableStateOf(false) }
	val perLine = itemsPerLine(isPoster = false)

	HeaderPage(
		title = collection?.name.orEmpty(),
		onBackClick = onBackClick,
		action = {
			Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
				GlassIconButton(R.drawable.lucide_list_filter, stringResource(R.string.sort_order), { isSorting = true })
				GlassIconButton(R.drawable.lucide_ellipsis, stringResource(R.string.edit_collection), { isEditing = true })
			}
		}
	) {
		if (collection == null) {
			return@HeaderPage
		}
		if (collection.shows.isEmpty()) {
			item { EmptyCollection() }
		}
		cardGrid(collection.sortedShows, key = { it.libraryId }, isPoster = false, itemsPerLine = perLine) { show, modifier ->
			CollectionShowCard(show, collection, onItemClick, onPlayClick, modifier)
		}
	}

	if (collection != null && isSorting) {
		SortPanel(collection, viewModel, onDismiss = { isSorting = false })
	}
	if (collection != null && isEditing) {
		EditPanel(collection, viewModel, onDeleted = onBackClick, onDismiss = { isEditing = false })
	}
}

@Composable
private fun EmptyCollection() {
	Text(
		text = stringResource(R.string.collection_empty),
		modifier = Modifier
			.fillMaxWidth()
			.padding(horizontal = 32.dp)
			.padding(top = 48.dp),
		color = KinoColors.TextSecondary,
		style = KinoType.Facts,
		textAlign = TextAlign.Center
	)
}

@Composable
private fun SortPanel(collection: OwnCollection, viewModel: CollectionViewModel, onDismiss: () -> Unit) {
	GlassPanel(stringResource(R.string.sort_order), onDismiss) {
		CollectionOrder.entries.forEach { order ->
			val label = when (order) {
				CollectionOrder.Added -> R.string.collection_order_added
				CollectionOrder.Title -> R.string.collection_order_title
				CollectionOrder.Manual -> R.string.collection_order_manual
			}

			PanelChoice(
				text = stringResource(label),
				isSelected = order == collection.sortOrder,
				onClick = {
					onDismiss()
					viewModel.sort(collection.id, order)
				}
			)
		}
	}
}

/** Renames or deletes the collection. */
@Composable
private fun EditPanel(
	collection: OwnCollection,
	viewModel: CollectionViewModel,
	onDeleted: () -> Unit,
	onDismiss: () -> Unit
) {
	var isAskingToDelete by rememberSaveable { mutableStateOf(false) }

	if (isAskingToDelete) {
		ConfirmPanel(
			action = stringResource(R.string.delete_collection),
			icon = R.drawable.lucide_trash_2,
			question = stringResource(R.string.delete_collection_message),
			onConfirm = { viewModel.delete(collection.id, onDeleted) },
			onDismiss = onDismiss
		)
		return
	}

	GlassPanel(stringResource(R.string.edit_collection), onDismiss) {
		NameForm(collection.name, stringResource(R.string.collection_name)) { name ->
			viewModel.rename(collection.id, name)
			onDismiss()
		}
		PanelAction(
			text = stringResource(R.string.delete_collection),
			icon = R.drawable.lucide_trash_2,
			onClick = { isAskingToDelete = true },
			isDestructive = true
		)
	}
}

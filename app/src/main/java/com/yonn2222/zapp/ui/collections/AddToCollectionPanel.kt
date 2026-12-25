package com.yonn2222.zapp.ui.collections

import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.yonn2222.zapp.R
import com.yonn2222.zapp.data.collections.MAX_COLLECTIONS
import com.yonn2222.zapp.data.library.KeptTitle
import com.yonn2222.zapp.ui.components.GlassButton
import com.yonn2222.zapp.ui.components.panel.GlassPanel
import com.yonn2222.zapp.ui.components.panel.NameForm
import com.yonn2222.zapp.ui.components.panel.PanelAction
import com.yonn2222.zapp.ui.components.panel.PanelChoice
import com.yonn2222.zapp.ui.components.panel.PanelText
import org.koin.androidx.compose.koinViewModel

/**
 * "Merken" keeps to the list with one tap, a long press offers the collections.
 */
@Composable
fun SaveButton(
	isSaved: Boolean,
	onClick: () -> Unit,
	onChooseCollection: () -> Unit,
	modifier: Modifier = Modifier
) {
	GlassButton(
		text = stringResource(if (isSaved) R.string.remove_from_list else R.string.add_to_list),
		icon = if (isSaved) R.drawable.lucide_check else R.drawable.lucide_plus,
		onClick = onClick,
		modifier = modifier,
		longClickLabel = stringResource(R.string.add_to_collection),
		onLongClick = onChooseCollection
	)
}

/** All collections with a check on those that hold the title, and a new one. */
@Composable
fun AddToCollectionPanel(title: KeptTitle, onDismiss: () -> Unit) {
	val viewModel: CollectionViewModel = koinViewModel()
	val collections by viewModel.collections.collectAsStateWithLifecycle()
	var isNaming by rememberSaveable { mutableStateOf(false) }

	GlassPanel(stringResource(R.string.add_to_collection), onDismiss) {
		if (isNaming) {
			NameForm("", stringResource(R.string.collection_name)) { name ->
				viewModel.create(name, title)
				isNaming = false
			}
			return@GlassPanel
		}

		val loaded = collections ?: return@GlassPanel

		loaded.forEach { collection ->
			PanelChoice(
				text = collection.name,
				isSelected = title.libraryId in collection,
				onClick = { viewModel.toggle(title, collection.id) },
				role = Role.Checkbox
			)
		}
		if (loaded.size >= MAX_COLLECTIONS) {
			PanelText(stringResource(R.string.collections_full), Modifier.padding(top = 8.dp))
		} else {
			PanelAction(stringResource(R.string.new_collection), R.drawable.lucide_plus, onClick = { isNaming = true })
		}
	}
}

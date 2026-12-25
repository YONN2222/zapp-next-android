package com.yonn2222.zapp.ui.collections

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.yonn2222.zapp.R
import com.yonn2222.zapp.data.collections.CollectionShow
import com.yonn2222.zapp.data.collections.MAX_COLLECTIONS
import com.yonn2222.zapp.data.collections.OwnCollection
import com.yonn2222.zapp.ui.components.CatalogImage
import com.yonn2222.zapp.ui.components.RowSection
import com.yonn2222.zapp.ui.components.cover
import com.yonn2222.zapp.ui.components.kinoClickable
import com.yonn2222.zapp.ui.components.landscapeWidth
import com.yonn2222.zapp.ui.components.panel.GlassPanel
import com.yonn2222.zapp.ui.components.panel.NameForm
import com.yonn2222.zapp.ui.television.StageInfo
import com.yonn2222.zapp.ui.television.TelevisionCard
import com.yonn2222.zapp.ui.theme.KinoColors
import com.yonn2222.zapp.ui.theme.KinoShapes
import com.yonn2222.zapp.ui.theme.KinoType
import com.yonn2222.zapp.ui.theme.LocalAppearance
import com.yonn2222.zapp.ui.theme.isTelevision
import org.koin.androidx.compose.koinViewModel

/** The collections of "Meine Liste", with a card for a new one. */
@Composable
fun CollectionsRow(onCollectionClick: (String) -> Unit) {
	val viewModel: CollectionViewModel = koinViewModel()
	val collections by viewModel.collections.collectAsStateWithLifecycle()
	var isNaming by rememberSaveable { mutableStateOf(false) }
	val loaded = collections ?: return

	RowSection(stringResource(R.string.collections)) {
		items(loaded, key = { it.id }) { collection ->
			CollectionCard(collection, onClick = { onCollectionClick(collection.id) })
		}
		if (loaded.size < MAX_COLLECTIONS) {
			item { NewCollectionCard(onClick = { isNaming = true }) }
		}
	}

	if (isNaming) {
		GlassPanel(stringResource(R.string.new_collection), onDismiss = { isNaming = false }) {
			NameForm("", stringResource(R.string.collection_name)) { name ->
				viewModel.create(name)
				isNaming = false
			}
		}
	}
}

/** Up to 4 covers as a tile, the name and the number of titles. */
@Composable
private fun CollectionCard(collection: OwnCollection, onClick: () -> Unit) {
	val covers = collection.sortedShows.take(4)
	val count = collection.shows.size

	TileCard(
		title = collection.name,
		subtitle = pluralStringResource(R.plurals.titles_count, count, count),
		imageUrl = covers.firstOrNull()?.coverUrl,
		onClick = onClick
	) {
		Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(2.dp)) {
			repeat(2) { line ->
				Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
					repeat(2) { column ->
						val cell = Modifier
							.weight(1f)
							.fillMaxHeight()
						val show = covers.getOrNull(line * 2 + column)

						if (show == null) {
							Box(cell.background(KinoColors.SelectedChoice))
						} else {
							CatalogImage(show.coverUrl, contentDescription = null, modifier = cell)
						}
					}
				}
			}
		}
	}
}

private val CollectionShow.coverUrl: String?
	get() = item?.run { landscapeImageUrl ?: portraitImageUrl } ?: show?.imageUrl

@Composable
private fun NewCollectionCard(onClick: () -> Unit) {
	TileCard(stringResource(R.string.new_collection), subtitle = null, imageUrl = null, onClick = onClick) {
		Icon(
			painter = painterResource(R.drawable.lucide_plus),
			contentDescription = null,
			modifier = Modifier
				.align(Alignment.Center)
				.size(28.dp)
		)
	}
}

@Composable
private fun TileCard(
	title: String,
	subtitle: String?,
	/** Televisions show it large. */
	imageUrl: String?,
	onClick: () -> Unit,
	tile: @Composable BoxScope.() -> Unit
) {
	val showsTitle = LocalAppearance.current.showsCardTitles

	if (isTelevision()) {
		TelevisionCard(StageInfo(title, subtitle, text = null, imageUrl), onClick) {
			Box(Modifier.fillMaxSize(), content = tile)
		}
		return
	}

	Column(
		Modifier
			.width(landscapeWidth)
			.kinoClickable(KinoShapes.Cover, onClick = onClick)
			// screen readers always get the title
			.semantics(mergeDescendants = true) { if (!showsTitle) contentDescription = title }
	) {
		Box(
			Modifier
				.aspectRatio(16f / 9f)
				.cover(),
			content = tile
		)

		if (showsTitle) {
			Text(
				text = title,
				modifier = Modifier.padding(top = 8.dp),
				style = KinoType.CardTitle,
				maxLines = 1,
				overflow = TextOverflow.Ellipsis
			)
			subtitle?.let { Text(it, color = KinoColors.TextSecondary, style = KinoType.CardMeta) }
		}
	}
}

package com.yonn2222.zapp.ui.components

import android.content.Context
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import coil3.SingletonImageLoader
import coil3.request.ImageRequest
import coil3.size.Precision
import coil3.size.Scale
import coil3.size.Size
import com.yonn2222.zapp.data.catalog.CatalogItem
import com.yonn2222.zapp.data.catalog.JoinedRow
import com.yonn2222.zapp.data.network.LOADED_AHEAD
import com.yonn2222.zapp.data.network.MeteredNetwork
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.launch
import org.koin.compose.koinInject

private const val COVERS_AHEAD_ON_MOBILE_DATA = 2
private const val ROWS_AHEAD = 2

/** Loads the covers of the next screen of a row, more would be too many requests for the servers. */
@Composable
fun LoadCoversAhead(listState: LazyListState, items: List<CatalogItem>, isPoster: Boolean) {
	val loader = coverLoader()
	val coversAhead = itemsPerLine(isPoster)

	LaunchedEffect(listState, items, isPoster, coversAhead) {
		val count = if (loader.meteredNetwork.isUsed) COVERS_AHEAD_ON_MOBILE_DATA else coversAhead

		snapshotFlow { listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index }
			.filterNotNull()
			// what is no longer ahead does not have to wait in the queue any more
			.collectLatest { lastVisible -> loader.load(items.drop(lastVisible + 1).take(count), isPoster) }
	}
}

/** Loads the first covers of the next rows of a page, but never on mobile data. */
@Composable
fun LoadRowsAhead(listState: LazyListState, rows: List<JoinedRow>) {
	val loader = coverLoader()
	val postersPerLine = itemsPerLine(isPoster = true)
	val landscapesPerLine = itemsPerLine(isPoster = false)

	LaunchedEffect(listState, rows) {
		snapshotFlow { listState.layoutInfo.visibleItemsInfo.lastOrNull()?.key }.collectLatest { lastVisible ->
			val index = rows.indexOfFirst { it.key == lastVisible }

			if (index != -1 && !loader.meteredNetwork.isUsed) {
				coroutineScope {
					rows.drop(index + 1).take(ROWS_AHEAD).forEach { row ->
						val isPoster = showsPosters(row.items)
						val items = row.items.take(if (isPoster) postersPerLine else landscapesPerLine)
						launch { loader.load(items, isPoster) }
					}
				}
			}
		}
	}
}

/** The same question a card asks. With another one, each of them replaces the picture of the other in the memory. */
fun ImageRequest.Builder.sizeOfCard(width: Int, height: Int): ImageRequest.Builder =
	size(Size(width, height)).scale(Scale.FILL).precision(Precision.INEXACT)

@Composable
private fun coverLoader() = CoverLoader(LocalContext.current, LocalDensity.current, posterWidth, landscapeWidth, koinInject())

private class CoverLoader(
	private val context: Context,
	private val density: Density,
	private val posterWidth: Dp,
	private val landscapeWidth: Dp,
	val meteredNetwork: MeteredNetwork
) {

	/** In the size of the cards, so they find the images in the memory. */
	suspend fun load(items: List<CatalogItem>, isPoster: Boolean) = coroutineScope {
		val width = with(density) { (if (isPoster) posterWidth else landscapeWidth).roundToPx() }
		val height = if (isPoster) width * 4 / 3 else width * 9 / 16

		items.forEach { item ->
			val request = ImageRequest.Builder(context)
				.data(if (isPoster) item.portraitImageUrl else item.landscapeCover)
				.sizeOfCard(width, height)
				.apply { extras[LOADED_AHEAD] = true }
				.build()
			launch { SingletonImageLoader.get(context).execute(request) }
		}
	}
}

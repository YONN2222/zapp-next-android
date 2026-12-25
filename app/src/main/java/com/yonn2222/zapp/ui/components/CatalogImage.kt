package com.yonn2222.zapp.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import com.yonn2222.zapp.data.network.IS_MAIN_PICTURE
import com.yonn2222.zapp.data.network.IS_STORED_PICTURE
import com.yonn2222.zapp.data.network.NetworkReturns
import com.yonn2222.zapp.ui.theme.KinoColors
import com.yonn2222.zapp.ui.theme.KinoType
import org.koin.compose.koinInject

/** Image from the web that fills its space, with a dark area until it is loaded. */
@Composable
fun CatalogImage(
	url: String?,
	contentDescription: String?,
	modifier: Modifier = Modifier,
	alignment: Alignment = Alignment.Center,
	/** Can be read until the picture is there. */
	title: String? = null,
	/** The large picture of a page. */
	isMainPicture: Boolean = false,
	networkReturns: NetworkReturns = koinInject()
) {
	val context = LocalContext.current
	val returnCount by networkReturns.count.collectAsState()
	var hasFailed by remember(url) { mutableStateOf(false) }
	var attempt by remember(url) { mutableIntStateOf(0) }

	LaunchedEffect(returnCount) {
		if (hasFailed) {
			hasFailed = false
			attempt++
		}
	}

	Box(modifier.background(KinoColors.Surface)) {
		if (title != null) {
			Text(
				text = title,
				modifier = Modifier
					.align(Alignment.Center)
					.padding(10.dp)
					.clearAndSetSemantics {},
				color = KinoColors.TextSecondary,
				style = KinoType.CardTitle,
				textAlign = TextAlign.Center,
				maxLines = 4,
				overflow = TextOverflow.Ellipsis
			)
		}
		if (isMainPicture && url != null) {
			StoredPicture(url, alignment, Modifier.matchParentSize())
		}
		key(attempt) {
			AsyncImage(
				model = ImageRequest.Builder(context)
					.data(url)
					.apply { extras[IS_MAIN_PICTURE] = isMainPicture }
					.build(),
				contentDescription = contentDescription,
				modifier = Modifier.matchParentSize(),
				onError = { hasFailed = true },
				alignment = alignment,
				contentScale = ContentScale.Crop
			)
		}
	}
}

/** A size of the picture that is already on the device, below the one that is still loading. */
@Composable
private fun StoredPicture(url: String, alignment: Alignment, modifier: Modifier) {
	AsyncImage(
		model = ImageRequest.Builder(LocalContext.current)
			.data(url)
			.apply {
				extras[IS_MAIN_PICTURE] = true
				extras[IS_STORED_PICTURE] = true
			}
			.build(),
		contentDescription = null,
		modifier = modifier,
		alignment = alignment,
		contentScale = ContentScale.Crop
	)
}

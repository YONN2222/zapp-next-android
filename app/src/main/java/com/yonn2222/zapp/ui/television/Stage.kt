package com.yonn2222.zapp.ui.television

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import com.yonn2222.zapp.data.catalog.CatalogItem
import com.yonn2222.zapp.ui.components.factsText
import com.yonn2222.zapp.ui.components.landscapeCover
import kotlin.time.Duration.Companion.milliseconds
import kotlinx.coroutines.delay

/** So nothing is loaded while somebody holds a key. */
private val REST_BEFORE_CHANGE = 300.milliseconds

/** What the area at the top of a [StagePage] tells about the focused card. */
@Immutable
data class StageInfo(val title: String, val facts: String?, val text: String?, val imageUrl: String?)

class Stage {
	var shown by mutableStateOf<StageInfo?>(null)
}

/** Null on pages that show nothing about their cards. */
val LocalStage = compositionLocalOf<Stage?> { null }

@Composable
fun stageInfo(item: CatalogItem, note: String? = null) = StageInfo(
	title = item.title,
	facts = listOfNotNull(note, factsText(item)).joinToString(", "),
	text = item.description,
	imageUrl = item.landscapeCover
)

/** For cards: the large picture changes to this one when the focus rests on it. */
@Composable
fun Modifier.showsOnStage(info: StageInfo): Modifier {
	val stage = LocalStage.current ?: return this
	var hasFocus by remember { mutableStateOf(false) }

	LaunchedEffect(stage, info, hasFocus) {
		if (hasFocus) {
			// a page that comes back is still empty
			if (stage.shown != null) delay(REST_BEFORE_CHANGE)
			stage.shown = info
		}
	}

	return onFocusChanged { hasFocus = it.hasFocus }
}

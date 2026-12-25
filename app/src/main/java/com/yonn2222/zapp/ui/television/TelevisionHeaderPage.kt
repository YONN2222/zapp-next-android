package com.yonn2222.zapp.ui.television

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.yonn2222.zapp.ui.theme.KinoSpacing
import com.yonn2222.zapp.ui.theme.KinoType
import com.yonn2222.zapp.ui.theme.isTelevision

private val EDGE = 27.dp

/** Rows of settings do not get longer than this, the eye would lose the way to their end. */
private val SETTING_WIDTH = 560.dp

/** Page with a title and a list, without a button to go back, because the remote control has one. */
@Composable
fun TelevisionHeaderPage(
	title: String,
	listState: LazyListState,
	action: (@Composable () -> Unit)?,
	searchField: (@Composable () -> Unit)?,
	content: LazyListScope.() -> Unit
) {
	val margin = KinoSpacing.PageMargin

	Column(
		Modifier
			.fillMaxSize()
			.padding(top = EDGE)
	) {
		Row(
			modifier = Modifier
				.fillMaxWidth()
				.heightIn(min = 48.dp)
				.padding(start = margin, end = 48.dp),
			horizontalArrangement = Arrangement.spacedBy(12.dp),
			verticalAlignment = Alignment.CenterVertically
		) {
			Text(
				text = title,
				modifier = Modifier
					.weight(1f)
					.semantics { heading() },
				style = KinoType.WideHeroTitle,
				maxLines = 1,
				overflow = TextOverflow.Ellipsis
			)
			action?.invoke()
		}
		searchField?.let {
			Box(Modifier.padding(start = margin, end = 48.dp, top = 8.dp)) { it() }
		}

		LazyColumn(
			modifier = Modifier
				.padding(top = 10.dp)
				.weight(1f)
				.startsFocus(),
			state = listState,
			contentPadding = PaddingValues(top = 8.dp, bottom = EDGE),
			content = content
		)
	}
}

/** For rows with a title at their start and a switch or a symbol at their end. */
@Composable
fun Modifier.settingWidth(): Modifier = if (isTelevision()) widthIn(max = SETTING_WIDTH) else this

/** Around a row that begins further to the right, so it ends where the others end. */
@Composable
fun Modifier.indentedSetting(indent: Dp): Modifier {
	val width = if (isTelevision()) widthIn(max = SETTING_WIDTH + KinoSpacing.PageMargin * 2) else this
	return width.padding(start = indent)
}

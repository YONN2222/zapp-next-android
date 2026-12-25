package com.yonn2222.zapp.ui.television

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.yonn2222.zapp.R
import com.yonn2222.zapp.ui.components.GlassButton
import com.yonn2222.zapp.ui.theme.KinoColors
import com.yonn2222.zapp.ui.theme.KinoSpacing
import com.yonn2222.zapp.ui.theme.KinoType

private val LETTERS_WIDTH = 260.dp

/** Space between the letters and the results. */
private val RESULTS_MARGIN = 32.dp

/** Results beside each other, their titles stand on the pictures. */
const val RESULTS_PER_LINE = 3

/** Letters at the left, results at the right. */
@Composable
fun TelevisionSearch(
	text: TextFieldState,
	placeholder: String,
	listState: LazyListState,
	/** Null if there is nothing to customize. */
	onCustomizeClick: (() -> Unit)?,
	content: LazyListScope.() -> Unit
) {
	Row(
		Modifier
			.fillMaxSize()
			.padding(start = KinoSpacing.PageMargin)
	) {
		Column(
			modifier = Modifier
				.width(LETTERS_WIDTH)
				.fillMaxHeight()
				.padding(vertical = 27.dp),
			verticalArrangement = Arrangement.spacedBy(14.dp)
		) {
			SearchedText(text, placeholder)
			LetterGrid(text, Modifier.startsFocus())
			onCustomizeClick?.let {
				GlassButton(stringResource(R.string.customize_search), R.drawable.lucide_sliders_horizontal, it)
			}
		}

		CompositionLocalProvider(LocalTelevisionMargin provides RESULTS_MARGIN) {
			LazyColumn(
				modifier = Modifier
					.weight(1f)
					.fillMaxHeight(),
				state = listState,
				contentPadding = PaddingValues(vertical = 27.dp),
				content = content
			)
		}
	}
}

@Composable
private fun SearchedText(text: TextFieldState, placeholder: String) {
	Row(
		modifier = Modifier
			.fillMaxWidth()
			.height(48.dp),
		horizontalArrangement = Arrangement.spacedBy(10.dp),
		verticalAlignment = Alignment.CenterVertically
	) {
		Icon(painterResource(R.drawable.lucide_search), null, Modifier.size(22.dp))
		Text(
			text = text.text.toString().ifEmpty { placeholder },
			modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
			color = if (text.text.isEmpty()) KinoColors.TextSecondary else KinoColors.Text,
			style = KinoType.LiveTitle,
			maxLines = 1,
			// the end is what somebody has just entered
			overflow = TextOverflow.StartEllipsis
		)
	}
}

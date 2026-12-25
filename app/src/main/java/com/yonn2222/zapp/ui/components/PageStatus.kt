package com.yonn2222.zapp.ui.components

import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.yonn2222.zapp.R
import com.yonn2222.zapp.ui.theme.KinoColors
import com.yonn2222.zapp.ui.theme.KinoShapes
import com.yonn2222.zapp.ui.theme.KinoSpacing
import com.yonn2222.zapp.ui.theme.KinoType
import com.yonn2222.zapp.ui.theme.isTelevision

private const val PLACEHOLDER_ROWS = 4
private const val PLACEHOLDER_CARDS = 6

/** For pages without content. Part of the list, because a list takes the touches of everything behind it. */
fun LazyListScope.pageStatus(isLoading: Boolean, onRetryClick: () -> Unit) {
	if (isLoading) {
		items(PLACEHOLDER_ROWS) { PlaceholderRow() }
	} else {
		pageMessage(R.string.catalog_unavailable, R.string.try_again, onRetryClick)
	}
}

/** Says why a page has no content and offers what helps. */
fun LazyListScope.pageMessage(@StringRes text: Int, @StringRes button: Int, onClick: () -> Unit) {
	item {
		PageMessage(
			text = stringResource(text),
			button = stringResource(button),
			onClick = onClick,
			modifier = Modifier
				.fillMaxWidth()
				.fillParentMaxHeight(0.7f)
		)
	}
}

/** Has the size of a row, so nothing moves when the content arrives. */
@Composable
private fun PlaceholderRow() {
	val description = stringResource(R.string.loading)

	Column(
		Modifier
			.padding(top = KinoSpacing.AboveRow, start = KinoSpacing.PageMargin)
			.semantics { contentDescription = description }
	) {
		Spacer(
			Modifier
				.height(24.dp)
				.width(160.dp)
				.background(KinoColors.Surface, KinoShapes.Capsule)
		)
		Row(
			modifier = Modifier
				.padding(top = 12.dp)
				.fillMaxWidth()
				.clipToBounds()
				.wrapContentWidth(Alignment.Start, unbounded = true),
			horizontalArrangement = Arrangement.spacedBy(KinoSpacing.BetweenItems)
		) {
			repeat(PLACEHOLDER_CARDS) {
				Spacer(
					Modifier
						.width(posterWidth)
						.aspectRatio(3f / 4f)
						.background(KinoColors.Surface, KinoShapes.Cover)
				)
			}
		}
	}
}

@Composable
private fun PageMessage(text: String, button: String, onClick: () -> Unit, modifier: Modifier) {
	val isTelevision = isTelevision()

	Column(
		modifier = if (isTelevision) modifier.padding(horizontal = KinoSpacing.PageMargin) else modifier.padding(32.dp),
		verticalArrangement = Arrangement.spacedBy(16.dp, if (isTelevision) Alignment.Top else Alignment.CenterVertically),
		horizontalAlignment = if (isTelevision) Alignment.Start else Alignment.CenterHorizontally
	) {
		Text(text, style = KinoType.Facts, textAlign = if (isTelevision) TextAlign.Start else TextAlign.Center)
		PrimaryButton(button, icon = null, onClick = onClick)
	}
}

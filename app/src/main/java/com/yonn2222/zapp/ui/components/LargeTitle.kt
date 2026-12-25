package com.yonn2222.zapp.ui.components

import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import com.yonn2222.zapp.ui.theme.KinoTheme
import com.yonn2222.zapp.ui.theme.KinoType

private val WORD_ENDS = Regex("[\\s-]+")

/** Title of a film or a series. It gets smaller if its longest word would be cut in the middle otherwise. */
@Composable
fun LargeTitle(
	text: String,
	style: TextStyle,
	modifier: Modifier = Modifier,
	textAlign: TextAlign? = null,
	maxLines: Int = Int.MAX_VALUE
) {
	val textMeasurer = rememberTextMeasurer()

	BoxWithConstraints(modifier) {
		val availableWidth = constraints.maxWidth
		val fittingStyle = remember(text, style, availableWidth) {
			val longestWord = text.split(WORD_ENDS).maxOf { textMeasurer.measure(it, style, softWrap = false).size.width }
			// one percent less, letters do not shrink evenly
			val scale = if (longestWord > availableWidth) 0.99f * availableWidth / longestWord else 1f
			style.copy(fontSize = style.fontSize * scale, lineHeight = style.lineHeight * scale)
		}

		Text(text, style = fittingStyle, textAlign = textAlign, maxLines = maxLines, overflow = TextOverflow.Ellipsis)
	}
}

@Preview(widthDp = 320)
@Composable
private fun LargeTitlePreview() {
	KinoTheme {
		LargeTitle("Das Weihnachtsabenteuer", KinoType.Display)
	}
}

package com.yonn2222.zapp.ui.television

import androidx.compose.foundation.background
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.clearText
import androidx.compose.foundation.text.input.delete
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.yonn2222.zapp.R
import com.yonn2222.zapp.ui.components.kinoClickable
import com.yonn2222.zapp.ui.theme.KinoColors
import com.yonn2222.zapp.ui.theme.KinoShapes
import com.yonn2222.zapp.ui.theme.KinoType

private val letterLines = listOf("abcdef", "ghijkl", "mnopqr", "stuvwx", "yzäöüß", "123456", "7890-&")
private val KEY_HEIGHT = 36.dp
private val BETWEEN_KEYS = 4.dp

/** Enters text with a remote control, the keyboard of the system would cover the results. */
@Composable
fun LetterGrid(text: TextFieldState, modifier: Modifier = Modifier) {
	Column(
		modifier = modifier.focusGroup(),
		verticalArrangement = Arrangement.spacedBy(BETWEEN_KEYS)
	) {
		letterLines.forEach { line ->
			KeyLine {
				line.forEach { letter ->
					Key(letter.toString(), onClick = { text.edit { append(letter) } }) {
						Text(letter.toString(), style = KinoType.Category)
					}
				}
			}
		}
		KeyLine {
			Key(stringResource(R.string.space), onClick = { text.edit { append(' ') } }) {
				Text(stringResource(R.string.space), style = KinoType.Meta)
			}
			Key(stringResource(R.string.delete_letter), onClick = { text.edit { if (length > 0) delete(length - 1, length) } }) {
				Icon(painterResource(R.drawable.lucide_delete), null, Modifier.size(20.dp))
			}
			Key(stringResource(R.string.clear_text), onClick = text::clearText) {
				Icon(painterResource(R.drawable.lucide_x), null, Modifier.size(20.dp))
			}
		}
	}
}

@Composable
private fun KeyLine(keys: @Composable RowScope.() -> Unit) {
	Row(horizontalArrangement = Arrangement.spacedBy(BETWEEN_KEYS), content = keys)
}

@Composable
private fun RowScope.Key(name: String, onClick: () -> Unit, symbol: @Composable () -> Unit) {
	Box(
		modifier = Modifier
			.weight(1f)
			.height(KEY_HEIGHT)
			.kinoClickable(KinoShapes.Key, onClick = onClick)
			.background(KinoColors.Surface, KinoShapes.Key)
			.semantics(mergeDescendants = true) { contentDescription = name },
		contentAlignment = Alignment.Center
	) {
		Box(Modifier.clearAndSetSemantics {}) { symbol() }
	}
}

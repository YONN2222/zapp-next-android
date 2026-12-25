package com.yonn2222.zapp.ui.components

import androidx.annotation.DrawableRes
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.OutputTransformation
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.clearText
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.yonn2222.zapp.R
import com.yonn2222.zapp.ui.theme.KinoColors
import com.yonn2222.zapp.ui.theme.KinoShapes
import com.yonn2222.zapp.ui.theme.KinoType
import com.yonn2222.zapp.ui.theme.isTelevision

private val DOTS = OutputTransformation { replace(0, length, "\u2022".repeat(length)) }

/** Glass capsule with one line of text and a button that clears it. */
@Composable
fun GlassTextField(
	state: TextFieldState,
	placeholder: String,
	onSubmit: () -> Unit,
	modifier: Modifier = Modifier,
	@DrawableRes icon: Int? = null,
	imeAction: ImeAction = ImeAction.Done,
	inputTransformation: InputTransformation? = null,
	keyboardType: KeyboardType = KeyboardType.Unspecified,
	/** Shows dots instead of the text. */
	isSecret: Boolean = false
) {
	val interactionSource = remember { MutableInteractionSource() }
	val isFocused by interactionSource.collectIsFocusedAsState()
	// with fingers the cursor and the keyboard are enough
	val hasRing = isFocused && isTelevision()

	BasicTextField(
		state = state,
		interactionSource = interactionSource,
		modifier = modifier
			.fillMaxWidth()
			.semantics { contentDescription = placeholder },
		textStyle = KinoType.Facts.copy(color = KinoColors.Text),
		cursorBrush = SolidColor(KinoColors.Text),
		inputTransformation = inputTransformation,
		lineLimits = TextFieldLineLimits.SingleLine,
		keyboardOptions = KeyboardOptions(
			keyboardType = if (isSecret) KeyboardType.Password else keyboardType,
			imeAction = imeAction
		),
		outputTransformation = if (isSecret) DOTS else null,
		onKeyboardAction = { hideKeyboard ->
			onSubmit()
			hideKeyboard()
		},
		decorator = { textField ->
			Row(
				modifier = Modifier
					.then(if (hasRing) Modifier.focusRing(KinoShapes.Capsule) else Modifier)
					.clearGlass(KinoShapes.Capsule)
					.heightIn(min = 48.dp)
					.padding(start = 16.dp),
				verticalAlignment = Alignment.CenterVertically
			) {
				icon?.let {
					Icon(
						painter = painterResource(it),
						contentDescription = null,
						modifier = Modifier
							.padding(end = 10.dp)
							.size(20.dp)
					)
				}
				Box(Modifier.weight(1f)) {
					if (state.text.isEmpty()) {
						Text(
							text = placeholder,
							color = KinoColors.TextSecondary,
							style = KinoType.Facts,
							maxLines = 1,
							overflow = TextOverflow.Ellipsis
						)
					}
					textField()
				}
				ClearButton(state)
			}
		}
	)
}

@Composable
private fun ClearButton(state: TextFieldState) {
	Box(Modifier.size(48.dp)) {
		if (state.text.isNotEmpty()) {
			Box(
				modifier = Modifier
					.matchParentSize()
					.kinoClickable(KinoShapes.Capsule) { state.clearText() },
				contentAlignment = Alignment.Center
			) {
				Icon(painterResource(R.drawable.lucide_x), stringResource(R.string.clear_text), Modifier.size(20.dp))
			}
		}
	}
}

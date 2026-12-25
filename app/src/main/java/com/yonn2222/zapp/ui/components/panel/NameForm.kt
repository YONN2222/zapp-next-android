package com.yonn2222.zapp.ui.components.panel

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.yonn2222.zapp.R
import com.yonn2222.zapp.ui.components.GlassTextField
import com.yonn2222.zapp.ui.components.PrimaryButton

/** A name in a [GlassPanel]. An empty one can not be saved. */
@Composable
fun NameForm(initialName: String, placeholder: String, onSave: (String) -> Unit) {
	val name = rememberTextFieldState(initialName)
	val focusRequester = remember { FocusRequester() }
	val saveIfNamed = { if (name.text.isNotBlank()) onSave(name.text.toString()) }

	LaunchedEffect(Unit) { focusRequester.requestFocus() }
	GlassTextField(
		state = name,
		placeholder = placeholder,
		onSubmit = saveIfNamed,
		modifier = Modifier.focusRequester(focusRequester)
	)
	PrimaryButton(
		text = stringResource(R.string.save),
		icon = null,
		onClick = saveIfNamed,
		modifier = Modifier
			.fillMaxWidth()
			.padding(top = 8.dp),
		isEnabled = name.text.isNotBlank()
	)
}

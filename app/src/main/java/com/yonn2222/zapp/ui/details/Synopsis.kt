package com.yonn2222.zapp.ui.details

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.yonn2222.zapp.ui.components.inOneParagraph
import com.yonn2222.zapp.ui.components.kinoClickable
import com.yonn2222.zapp.ui.theme.KinoShapes
import com.yonn2222.zapp.ui.theme.KinoType

/** Long texts are cut off until the user taps them, so the episodes stay close. */
@Composable
fun Synopsis(text: String) {
	var isExpanded by rememberSaveable { mutableStateOf(false) }

	Text(
		text = if (isExpanded) text else text.inOneParagraph(),
		modifier = Modifier
			.padding(vertical = 14.dp)
			.animateContentSize()
			.kinoClickable(KinoShapes.Cover) { isExpanded = !isExpanded },
		style = KinoType.Body,
		maxLines = if (isExpanded) Int.MAX_VALUE else 3,
		overflow = TextOverflow.Ellipsis
	)
}

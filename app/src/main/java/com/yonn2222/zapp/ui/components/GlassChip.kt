package com.yonn2222.zapp.ui.components

import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.yonn2222.zapp.ui.theme.KinoColors
import com.yonn2222.zapp.ui.theme.KinoShapes
import com.yonn2222.zapp.ui.theme.KinoType

/**
 * Small capsule, white if it is chosen.
 *
 * @param isSelected null if the chip is not a choice but does something
 * @param clickLabel what a tap does, for screen readers
 */
@Composable
fun GlassChip(
	text: String,
	onClick: () -> Unit,
	modifier: Modifier = Modifier,
	isSelected: Boolean? = null,
	@DrawableRes icon: Int? = null,
	clickLabel: String? = null
) {
	val color = if (isSelected == true) Color.Black else KinoColors.Text
	val background = if (isSelected == true) {
		Modifier.background(Color.White, KinoShapes.Capsule)
	} else {
		Modifier.clearGlass(KinoShapes.Capsule)
	}

	Row(
		modifier = modifier
			.minimumInteractiveComponentSize()
			.kinoClickable(KinoShapes.Capsule, onClick = onClick)
			.semantics {
				isSelected?.let { selected = it }
				clickLabel?.let { onClick(label = it, action = null) }
			}
			.then(background)
			.heightIn(min = 36.dp)
			.padding(horizontal = 14.dp),
		horizontalArrangement = Arrangement.spacedBy(6.dp),
		verticalAlignment = Alignment.CenterVertically
	) {
		icon?.let { Icon(painterResource(it), null, Modifier.size(16.dp), tint = color) }
		Text(text, color = color, style = KinoType.Button, maxLines = 1)
	}
}

package com.yonn2222.zapp.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.yonn2222.zapp.ui.theme.KinoColors
import com.yonn2222.zapp.ui.theme.KinoShapes
import com.yonn2222.zapp.ui.theme.KinoSpacing
import com.yonn2222.zapp.ui.theme.KinoType

/** Entry of a list with a landscape image on the left. */
@Composable
fun MediaRow(title: String, facts: String, imageUrl: String?, onClick: () -> Unit) {
	Row(
		modifier = Modifier
			.fillMaxWidth()
			.padding(horizontal = KinoSpacing.PageMargin)
			.padding(top = 14.dp)
			.kinoClickable(KinoShapes.Cover, onClick = onClick),
		horizontalArrangement = Arrangement.spacedBy(14.dp),
		verticalAlignment = Alignment.CenterVertically
	) {
		LandscapeImage(imageUrl, progress = null, Modifier.width(130.dp))
		Column(Modifier.weight(1f), Arrangement.spacedBy(2.dp)) {
			Text(title, style = KinoType.Button, maxLines = 2, overflow = TextOverflow.Ellipsis)
			Text(
				text = facts,
				color = KinoColors.TextSecondary,
				style = KinoType.Meta,
				maxLines = 2,
				overflow = TextOverflow.Ellipsis
			)
		}
	}
}

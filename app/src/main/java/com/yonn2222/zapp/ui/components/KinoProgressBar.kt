package com.yonn2222.zapp.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.progressSemantics
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.yonn2222.zapp.ui.theme.KinoColors
import com.yonn2222.zapp.ui.theme.KinoTheme

/** @param progress between 0 and 1 */
@Composable
fun KinoProgressBar(progress: Float, modifier: Modifier = Modifier, track: Color = KinoColors.ProgressTrack) {
	val safeProgress = progress.coerceIn(0f, 1f)
	val shape = RoundedCornerShape(2.dp)

	Box(
		modifier
			.fillMaxWidth()
			.height(4.dp)
			.background(track, shape)
			.progressSemantics(safeProgress)
	) {
		Box(
			Modifier
				.fillMaxHeight()
				.fillMaxWidth(safeProgress)
				.background(KinoColors.Text, shape)
		)
	}
}

@Preview
@Composable
private fun KinoProgressBarPreview() {
	KinoTheme {
		KinoProgressBar(progress = 0.4f, modifier = Modifier.padding(16.dp))
	}
}

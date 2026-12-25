package com.yonn2222.zapp.ui.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.yonn2222.zapp.R
import com.yonn2222.zapp.ui.collections.SaveButton
import com.yonn2222.zapp.ui.components.PrimaryButton
import com.yonn2222.zapp.ui.theme.KinoSpacing

/** Both buttons side by side, or below each other if the texts would be cut off. */
@Composable
fun HeroButtons(
	isSaved: Boolean,
	onPlayClick: () -> Unit,
	onSaveClick: () -> Unit,
	onChooseCollection: () -> Unit
) {
	val playButton: @Composable (Modifier) -> Unit = { modifier ->
		PrimaryButton(stringResource(R.string.play), R.drawable.lucide_play, onPlayClick, modifier)
	}

	BoxWithConstraints(Modifier.widthIn(max = 480.dp)) {
		// icon and padding keep their size, only the text grows with the font size
		val neededWidth = 54.dp + 76.dp * LocalDensity.current.fontScale
		val availableWidth = (maxWidth - KinoSpacing.BetweenItems) / 2

		if (availableWidth >= neededWidth) {
			Row(horizontalArrangement = Arrangement.spacedBy(KinoSpacing.BetweenItems)) {
				playButton(Modifier.weight(1f))
				SaveButton(isSaved, onSaveClick, onChooseCollection, Modifier.weight(1f))
			}
		} else {
			Column(verticalArrangement = Arrangement.spacedBy(KinoSpacing.BetweenItems)) {
				playButton(Modifier.fillMaxWidth())
				SaveButton(isSaved, onSaveClick, onChooseCollection, Modifier.fillMaxWidth())
			}
		}
	}
}

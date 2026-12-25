package com.yonn2222.zapp.player.ui

import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.yonn2222.zapp.R
import com.yonn2222.zapp.ui.components.clearGlass
import com.yonn2222.zapp.ui.theme.KinoColors
import com.yonn2222.zapp.ui.theme.KinoShapes
import com.yonn2222.zapp.ui.theme.KinoType

/** Short answer to a gesture. */
sealed interface PlayerHint {

	/** @param value between 0 and 1 */
	data class LevelChange(val level: Level, val value: Float) : PlayerHint

	/** @param count makes every jump a new hint */
	data class Jump(val isForward: Boolean, val seconds: Int, val count: Int) : PlayerHint
	data class Zoom(val isZoomed: Boolean) : PlayerHint
}

@Composable
fun BoxScope.PlayerHintView(hint: PlayerHint) = when (hint) {
	is PlayerHint.LevelChange -> LevelBar(
		icon = if (hint.level == Level.Brightness) R.drawable.lucide_sun else R.drawable.lucide_volume_2,
		value = hint.value,
		modifier = Modifier.align(if (hint.level == Level.Brightness) Alignment.CenterStart else Alignment.CenterEnd)
	)

	is PlayerHint.Jump -> HintCapsule(
		icon = if (hint.isForward) R.drawable.lucide_rotate_cw else R.drawable.lucide_rotate_ccw,
		text = if (hint.isForward) "+${hint.seconds}" else "-${hint.seconds}",
		modifier = Modifier.align(if (hint.isForward) Alignment.CenterEnd else Alignment.CenterStart)
	)

	is PlayerHint.Zoom -> HintCapsule(
		icon = R.drawable.lucide_maximize_2,
		text = stringResource(
			if (hint.isZoomed) R.string.player_zoom_state_cropped else R.string.player_zoom_state_boxed
		),
		modifier = Modifier.align(Alignment.TopCenter)
	)
}

@Composable
private fun HintCapsule(@DrawableRes icon: Int, text: String, modifier: Modifier) {
	Row(
		modifier = modifier
			.clearOfSystemBars()
			.padding(40.dp)
			.clearGlass(KinoShapes.Capsule)
			.height(48.dp)
			.padding(horizontal = 18.dp),
		horizontalArrangement = Arrangement.spacedBy(8.dp),
		verticalAlignment = Alignment.CenterVertically
	) {
		Icon(painterResource(icon), null, Modifier.size(22.dp))
		Text(text, style = KinoType.Button)
	}
}

@Composable
private fun LevelBar(@DrawableRes icon: Int, value: Float, modifier: Modifier) {
	Column(
		modifier = modifier
			.padding(24.dp)
			.clearGlass(KinoShapes.Capsule)
			.width(48.dp)
			.height(200.dp)
			.padding(vertical = 16.dp),
		verticalArrangement = Arrangement.spacedBy(12.dp),
		horizontalAlignment = Alignment.CenterHorizontally
	) {
		Box(
			modifier = Modifier
				.weight(1f)
				.width(5.dp)
				.background(KinoColors.PlayerTrack, KinoShapes.Capsule),
			contentAlignment = Alignment.BottomCenter
		) {
			Box(
				Modifier
					.fillMaxWidth()
					.fillMaxHeight(value)
					.background(KinoColors.Text, KinoShapes.Capsule)
			)
		}
		Icon(painterResource(icon), null, Modifier.size(22.dp))
	}
}

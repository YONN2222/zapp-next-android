package com.yonn2222.zapp.ui.components

import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.yonn2222.zapp.R
import com.yonn2222.zapp.ui.theme.KinoColors
import com.yonn2222.zapp.ui.theme.KinoShapes
import com.yonn2222.zapp.ui.theme.KinoTheme
import com.yonn2222.zapp.ui.theme.KinoType

/** Looks inactive, but the text stays readable. */
private const val DISABLED_ALPHA = 0.5f

private val primaryBackground = Brush.verticalGradient(listOf(Color.White, Color(0xFFECECEC)))

@Composable
fun PrimaryButton(
	text: String,
	@DrawableRes icon: Int?,
	onClick: () -> Unit,
	modifier: Modifier = Modifier,
	isEnabled: Boolean = true
) {
	KinoButton(
		text = text,
		icon = icon,
		contentColor = Color.Black,
		modifier = modifier
			.kinoClickable(KinoShapes.Capsule, isEnabled = isEnabled, onClick = onClick)
			.alpha(if (isEnabled) 1f else DISABLED_ALPHA)
			.background(primaryBackground, KinoShapes.Capsule)
	)
}

@Composable
fun GlassButton(
	text: String,
	@DrawableRes icon: Int?,
	onClick: () -> Unit,
	modifier: Modifier = Modifier,
	isEnabled: Boolean = true,
	longClickLabel: String? = null,
	onLongClick: (() -> Unit)? = null
) {
	KinoButton(
		text = text,
		icon = icon,
		contentColor = KinoColors.Text,
		modifier = modifier
			.kinoClickable(
				KinoShapes.Capsule,
				isEnabled = isEnabled,
				longClickLabel = longClickLabel,
				onLongClick = onLongClick,
				onClick = onClick
			)
			.alpha(if (isEnabled) 1f else DISABLED_ALPHA)
			.clearGlass(KinoShapes.Capsule)
	)
}

/** Round button that only shows an icon. */
@Composable
fun GlassIconButton(
	@DrawableRes icon: Int,
	contentDescription: String,
	onClick: () -> Unit,
	modifier: Modifier = Modifier,
	size: Dp = 48.dp,
	iconSize: Dp = 22.dp,
	isEnabled: Boolean = true
) {
	Box(
		modifier = modifier
			.size(size)
			.kinoClickable(KinoShapes.Capsule, isEnabled = isEnabled, onClick = onClick)
			.alpha(if (isEnabled) 1f else DISABLED_ALPHA)
			.clearGlass(KinoShapes.Capsule),
		contentAlignment = Alignment.Center
	) {
		Icon(painterResource(icon), contentDescription, Modifier.size(iconSize))
	}
}

@Composable
private fun KinoButton(
	text: String,
	@DrawableRes icon: Int?,
	contentColor: Color,
	modifier: Modifier
) {
	Row(
		modifier = modifier
			.heightIn(min = 48.dp)
			.padding(horizontal = 18.dp),
		horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
		verticalAlignment = Alignment.CenterVertically
	) {
		if (icon != null) {
			Icon(painterResource(icon), null, Modifier.size(22.dp), tint = contentColor)
		}
		Text(
			text = text,
			color = contentColor,
			style = KinoType.Button,
			maxLines = 1,
			overflow = TextOverflow.Ellipsis
		)
	}
}

@Preview
@Composable
private fun KinoButtonsPreview() {
	KinoTheme {
		Row(Modifier.padding(16.dp), Arrangement.spacedBy(10.dp)) {
			PrimaryButton("Abspielen", R.drawable.lucide_play, onClick = {})
			GlassButton("Merken", R.drawable.lucide_plus, onClick = {})
		}
	}
}

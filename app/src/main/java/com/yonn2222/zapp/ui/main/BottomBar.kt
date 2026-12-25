package com.yonn2222.zapp.ui.main

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.yonn2222.zapp.ui.components.GlassSurface
import com.yonn2222.zapp.ui.components.kinoClickable
import com.yonn2222.zapp.ui.theme.KinoColors
import com.yonn2222.zapp.ui.theme.KinoShapes
import com.yonn2222.zapp.ui.theme.KinoTheme
import com.yonn2222.zapp.ui.theme.KinoType
import com.yonn2222.zapp.ui.theme.isWideScreen
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.rememberHazeState

/** Floating glass bar with the main destinations. */
@Composable
fun BottomBar(
	destinations: List<Destination>,
	selected: Destination,
	onSelect: (Destination) -> Unit,
	behind: HazeState,
	modifier: Modifier = Modifier
) {
	GlassSurface(
		behind = behind,
		shape = KinoShapes.Capsule,
		modifier = modifier
			.navigationBarsPadding()
			.padding(horizontal = 12.dp, vertical = 8.dp)
			.widthIn(max = if (isWideScreen()) 360.dp else 480.dp)
			.fillMaxWidth()
			.height(64.dp)
	) {
		// space for the focus ring, which would be cut off by the bar
		BoxWithConstraints(Modifier.padding(6.dp)) {
			val itemWidth = maxWidth / destinations.size
			val selectedIndex = destinations.indexOf(selected)
			val selectionStart by animateDpAsState(itemWidth * selectedIndex.coerceAtLeast(0), tween(250))

			Spacer(
				Modifier
					.offset { IntOffset(selectionStart.roundToPx(), 0) }
					.width(itemWidth)
					.fillMaxHeight()
					.background(KinoColors.SelectedTab, KinoShapes.Capsule)
			)

			Row(
				Modifier
					.fillMaxSize()
					.selectableGroup()
			) {
				destinations.forEach { destination ->
					BottomBarItem(
						destination = destination,
						isSelected = destination == selected,
						onClick = { onSelect(destination) },
						modifier = Modifier.width(itemWidth)
					)
				}
			}
		}
	}
}

@Composable
private fun BottomBarItem(
	destination: Destination,
	isSelected: Boolean,
	onClick: () -> Unit,
	modifier: Modifier
) {
	val color = if (isSelected) KinoColors.Text else KinoColors.NavigationInactive

	Column(
		modifier = modifier
			.fillMaxHeight()
			.kinoClickable(KinoShapes.Capsule, Role.Tab, onClick = onClick)
			.semantics { selected = isSelected },
		horizontalAlignment = Alignment.CenterHorizontally,
		verticalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterVertically)
	) {
		Icon(painterResource(destination.icon), null, Modifier.size(22.dp), tint = color)
		Text(
			text = stringResource(destination.label),
			color = color,
			style = KinoType.NavLabel,
			maxLines = 1,
			overflow = TextOverflow.Ellipsis
		)
	}
}

@Preview
@Composable
private fun BottomBarPreview() {
	KinoTheme {
		BottomBar(Destination.entries, Destination.Home, onSelect = {}, behind = rememberHazeState())
	}
}

package com.yonn2222.zapp.ui.television

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.yonn2222.zapp.data.profiles.ProfileStore
import com.yonn2222.zapp.ui.profiles.HeaderProfilePicture
import com.yonn2222.zapp.ui.profiles.SwitchPanel
import com.yonn2222.zapp.ui.theme.KinoColors
import com.yonn2222.zapp.ui.theme.KinoShapes
import com.yonn2222.zapp.ui.theme.KinoType
import org.koin.compose.koinInject

private val CLOSED_WIDTH = 68.dp
private val OPEN_WIDTH = 215.dp
private val EDGE = 14.dp
private val ENTRY_HEIGHT = 38.dp

/** Hides the cards that scroll out of the page, without an edge. Ends before the ring around the first one. */
private val SHADE_WIDTH = 74.dp
private val shadeBehindIcons = listOf(Color.Black, Color.Transparent)

/** Main pages at the left edge: symbols, and their names while the rail is open. */
@Composable
fun RailBar(rail: Rail, pages: List<RailPage>, currentPage: RailPage, onPageClick: (RailPage) -> Unit) {
	DisposableEffect(rail) { onDispose { rail.isOpen = false } }

	Column(
		modifier = Modifier
			.fillMaxHeight()
			.width(if (rail.isOpen) OPEN_WIDTH else CLOSED_WIDTH)
			.drawBehind { if (!rail.isOpen) drawShade() }
			.onFocusChanged { rail.isOpen = it.hasFocus }
			.focusProperties {
				onEnter = { if (requestedFocusDirection == FocusDirection.Left) rail.open() }
				onExit = {
					when (requestedFocusDirection) {
						FocusDirection.Right -> rail.page.requestFocus()
						FocusDirection.Up, FocusDirection.Down, FocusDirection.Left -> cancelFocusChange()
					}
				}
			}
			.focusGroup()
			.selectableGroup()
			.padding(horizontal = EDGE, vertical = 24.dp),
		verticalArrangement = Arrangement.SpaceBetween
	) {
		val entry = @Composable { page: RailPage ->
			RailEntry(
				name = stringResource(page.label),
				isSelected = page == currentPage,
				isOpen = rail.isOpen,
				onClick = { onPageClick(page) },
				modifier = if (page == currentPage) Modifier.focusRequester(rail.selectedEntry) else Modifier
			) { color ->
				Icon(painterResource(page.icon), null, Modifier.size(20.dp), tint = color)
			}
		}

		RailProfile(rail.isOpen, onSettingsClick = { onPageClick(RailPage.Settings) })
		Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
			(pages - RailPage.Settings).forEach { entry(it) }
		}
		// keeps the others in the middle, also without settings
		Box(Modifier.height(ENTRY_HEIGHT)) {
			if (RailPage.Settings in pages) entry(RailPage.Settings)
		}
	}
}

/** Picture of the active profile, opens "Wer schaut?" or, with only one profile, the settings to add another one. */
@Composable
private fun RailProfile(isOpen: Boolean, onSettingsClick: () -> Unit, profiles: ProfileStore = koinInject()) {
	val allProfiles by profiles.profiles.collectAsState()
	val activeId by profiles.activeId.collectAsState()
	val active = allProfiles.find { it.id == activeId } ?: return
	var isChoosing by rememberSaveable { mutableStateOf(false) }

	RailEntry(
		name = active.name,
		isSelected = null,
		isOpen = isOpen,
		onClick = { if (allProfiles.size > 1) isChoosing = true else onSettingsClick() }
	) {
		// has the same middle as the symbols
		Box(Modifier.size(20.dp), contentAlignment = Alignment.Center) {
			HeaderProfilePicture(active, Modifier.requiredSize(28.dp))
		}
	}

	if (isChoosing) {
		SwitchPanel(profiles, onDismiss = { isChoosing = false })
	}
}

/** @param isSelected null for what is not a page */
@Composable
private fun RailEntry(
	name: String,
	isSelected: Boolean?,
	isOpen: Boolean,
	onClick: () -> Unit,
	modifier: Modifier = Modifier,
	symbol: @Composable (Color) -> Unit
) {
	var hasFocus by remember { mutableStateOf(false) }
	val color = when {
		hasFocus -> Color.Black
		isSelected == false -> KinoColors.RailInactive
		else -> KinoColors.Text
	}

	Row(
		modifier = modifier
			.drawBehind { if (isSelected == true && !isOpen) drawSelectionBar() }
			.onFocusChanged { hasFocus = it.isFocused }
			.clickable(interactionSource = null, indication = null, role = Role.Tab, onClick = onClick)
			.semantics {
				isSelected?.let { selected = it }
				contentDescription = name
			}
			.then(if (hasFocus) Modifier.background(Color.White, KinoShapes.Capsule) else Modifier)
			.then(if (isOpen) Modifier.fillMaxWidth() else Modifier)
			.height(ENTRY_HEIGHT)
			.padding(horizontal = 10.dp),
		horizontalArrangement = Arrangement.spacedBy(13.dp),
		verticalAlignment = Alignment.CenterVertically
	) {
		symbol(color)
		if (isOpen) {
			Text(
				text = name,
				modifier = Modifier.clearAndSetSemantics {},
				color = color,
				style = KinoType.Category,
				maxLines = 1,
				overflow = TextOverflow.Ellipsis
			)
		}
	}
}

private fun DrawScope.drawShade() {
	val width = SHADE_WIDTH.toPx()
	val shade = Brush.horizontalGradient(shadeBehindIcons, startX = width * 0.88f, endX = width)

	drawRect(shade, size = Size(width, size.height))
}

/** Small white bar at the edge of the screen. */
private fun DrawScope.drawSelectionBar() {
	val barSize = Size(3.dp.toPx(), 17.dp.toPx())

	drawRoundRect(
		color = KinoColors.Text,
		topLeft = Offset(-7.dp.toPx(), (size.height - barSize.height) / 2),
		size = barSize,
		cornerRadius = CornerRadius(barSize.width / 2)
	)
}

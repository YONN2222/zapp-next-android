package com.yonn2222.zapp.ui.components.panel

import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.InputMode
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.platform.LocalInputModeManager
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.yonn2222.zapp.R
import com.yonn2222.zapp.ui.components.GlassIconButton
import com.yonn2222.zapp.ui.components.glassEdge
import com.yonn2222.zapp.ui.television.LocalFocusMemory
import com.yonn2222.zapp.ui.theme.KinoShapes
import com.yonn2222.zapp.ui.theme.KinoType
import com.yonn2222.zapp.ui.theme.isWideScreen

private val MARGIN = 12.dp

/** What scrolls is cut off, so the ring around its first and last row needs room. */
private val ROOM_FOR_RING = 6.dp

/** The first selected row of a panel gets the focus, a panel can have several. */
class PanelFocus {
	var isTaken = false
}

val LocalPanelFocus = staticCompositionLocalOf { PanelFocus() }

/**
 * For every choice and confirmation. Comes from the bottom, on wide screens from the right.
 * Closes by a tap beside it, by the back button and by its round button.
 */
@Composable
fun GlassPanel(title: String, onDismiss: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
	val isWide = isWideScreen()
	val screenWidth = LocalWindowInfo.current.containerDpSize.width
	val panelFocus = remember { PanelFocus() }
	val contentFocusRequester = remember { FocusRequester() }
	val scrollState = rememberScrollState()
	val scroll = remember { PanelScroll(scrollState) }
	val usesKeys = LocalInputModeManager.current.inputMode == InputMode.Keyboard

	PanelWindow(
		isAtTheSide = isWide,
		width = if (isWide) 420.dp else screenWidth - MARGIN * 2,
		margin = MARGIN,
		onDismiss = onDismiss
	) {
		Column(
			Modifier
				.fillMaxWidth()
				.glassEdge(KinoShapes.Panel)
				.semantics { paneTitle = title }
				.padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 16.dp - ROOM_FOR_RING),
			verticalArrangement = Arrangement.spacedBy(12.dp - ROOM_FOR_RING)
		) {
			Row(verticalAlignment = Alignment.CenterVertically) {
				Text(
					text = title,
					modifier = Modifier
						.weight(1f)
						.padding(start = 12.dp)
						.semantics { heading() },
					style = KinoType.RowTitle
				)
				GlassIconButton(R.drawable.lucide_x, stringResource(R.string.close), onDismiss)
			}

			Column(
				modifier = Modifier
					.onPlaced { scroll.viewport = it }
					.verticalScroll(scrollState)
					.padding(vertical = ROOM_FOR_RING)
					.focusRequester(contentFocusRequester)
					.focusGroup(),
				verticalArrangement = Arrangement.spacedBy(4.dp)
			) {
				CompositionLocalProvider(
					LocalPanelFocus provides panelFocus,
					LocalPanelScroll provides scroll,
					LocalFocusMemory provides null
				) { content() }
			}
		}

		// after the content, so its rows come first
		LaunchedEffect(Unit) {
			// texts only take the focus when it is known that the panel scrolls
			withFrameNanos {}
			if (usesKeys && !panelFocus.isTaken) contentFocusRequester.requestFocus()
		}
	}
}

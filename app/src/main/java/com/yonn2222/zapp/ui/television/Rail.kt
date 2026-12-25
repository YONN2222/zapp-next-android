package com.yonn2222.zapp.ui.television

import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.focus.FocusRequester

/** Moves the focus between the rail and the page beside it. The rail is open while it has the focus. */
class Rail {
	var isOpen by mutableStateOf(false)

	/** Then going back once more leaves the app. */
	var isOpenedByBack = false
		private set

	/** Attached to the entry of the open page. */
	val selectedEntry = FocusRequester()

	/** Attached to the page, which gives the focus to the card that had it. */
	val page = FocusRequester()

	fun open(byBack: Boolean = false) {
		isOpenedByBack = byBack
		selectedEntry.requestFocus()
	}

	/** @return null for pages without the rail */
	fun pageOf(route: String?): RailPage? = RailPage.entries.find { it.route == route }
}

/** Null on phones and tablets and on pages without the rail. */
val LocalRail = compositionLocalOf<Rail?> { null }

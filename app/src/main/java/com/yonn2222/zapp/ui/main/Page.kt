package com.yonn2222.zapp.ui.main

import androidx.compose.runtime.Composable
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import com.yonn2222.zapp.ui.television.TelevisionPage
import com.yonn2222.zapp.ui.theme.isTelevision

/** Page of the app. On televisions it also takes care of the focus. */
fun NavGraphBuilder.page(route: String, content: @Composable (NavBackStackEntry) -> Unit) {
	composable(route) { entry ->
		if (isTelevision()) {
			TelevisionPage(route) { content(entry) }
		} else {
			content(entry)
		}
	}
}

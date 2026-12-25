package com.yonn2222.zapp.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.yonn2222.zapp.R
import com.yonn2222.zapp.ui.theme.isTelevision

@Composable
fun BackButton(onClick: () -> Unit, modifier: Modifier = Modifier) {
	// a remote control has its own key for it
	if (isTelevision()) return

	GlassIconButton(R.drawable.lucide_arrow_left, stringResource(R.string.back), onClick, modifier)
}

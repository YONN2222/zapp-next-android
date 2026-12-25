package com.yonn2222.zapp.player.ui

import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.systemBarsIgnoringVisibility
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

/**
 * Keeps clear of the camera and of the place of the system bars, also while they are hidden. So no
 * control lies below them when they come in, and none moves.
 */
@Composable
fun Modifier.clearOfSystemBars(): Modifier = windowInsetsPadding(systemBarsSpace())

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun systemBarsSpace(): WindowInsets = WindowInsets.systemBarsIgnoringVisibility.union(WindowInsets.displayCutout)

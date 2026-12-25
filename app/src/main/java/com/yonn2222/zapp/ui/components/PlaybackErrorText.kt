package com.yonn2222.zapp.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.yonn2222.zapp.R
import com.yonn2222.zapp.data.catalog.AgeBlockedException
import com.yonn2222.zapp.data.catalog.BroadcasterRestsException
import com.yonn2222.zapp.data.catalog.GeoBlockedException

/** Says in one line why a video can not be played. */
@Composable
fun playbackErrorText(error: Exception): String {
	return when (error) {
		is GeoBlockedException -> stringResource(R.string.geo_blocked)
		is AgeBlockedException ->
			stringResource(R.string.age_blocked, error.availableFrom.toString("HH:mm"))
		is BroadcasterRestsException -> stringResource(R.string.broadcaster_rests, error.broadcaster.displayName)
		else -> stringResource(R.string.playback_failed)
	}
}

package com.yonn2222.zapp.ui.profiles

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner
import com.yonn2222.zapp.R
import com.yonn2222.zapp.data.profiles.ProfileStore
import com.yonn2222.zapp.ui.components.panel.GlassPanel

/** Where the picture of the active profile is in the header of home, null while it is not there. */
val LocalHeaderPicturePlace = staticCompositionLocalOf<MutableState<Rect?>> { mutableStateOf(null) }

/**
 * The app, and above it the choice of the profile at a cold start and the PIN that leaves a kids profile.
 *
 * @param content all pages, another profile starts with fresh ones
 */
@Composable
fun ProfileRoot(profiles: ProfileStore, pages: ProfilePages, content: @Composable (profileId: String) -> Unit) {
	val activeId by profiles.activeId.collectAsState()
	val isChoosing by profiles.isChoosing.collectAsState()
	val requested by profiles.requested.collectAsState()
	var showsChoice by remember { mutableStateOf(profiles.isChoosing.value) }
	val headerPicturePlace = remember { mutableStateOf<Rect?>(null) }

	Box(Modifier.fillMaxSize()) {
		if (!isChoosing) {
			key(activeId) {
				CompositionLocalProvider(
					LocalViewModelStoreOwner provides remember { pages.ownerOf(activeId) },
					LocalHeaderPicturePlace provides headerPicturePlace
				) { content(activeId) }
			}
		}

		if (showsChoice) {
			ProfileChoice(profiles, headerPicturePlace.value, onFinished = { showsChoice = false })
		}
	}

	requested?.let { request ->
		val needsNewPin = profiles.needsNewPin(request.profileId)
		val title = if (needsNewPin) R.string.kids_profile else R.string.pin_enter

		GlassPanel(stringResource(title), onDismiss = profiles::cancelRequest) {
			if (needsNewPin) {
				PinCreation(profiles.kidsPin, onCreated = { profiles.activate(request.profileId) })
			} else {
				PinEntry(profiles.kidsPin) { profiles.activate(request.profileId, it) }
			}
		}
	}
}

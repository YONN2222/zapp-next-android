package com.yonn2222.zapp.ui.profiles

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import com.yonn2222.zapp.R
import com.yonn2222.zapp.data.profiles.Profile
import com.yonn2222.zapp.data.profiles.ProfileStore
import com.yonn2222.zapp.ui.components.kinoClickable
import com.yonn2222.zapp.ui.components.panel.GlassPanel
import com.yonn2222.zapp.ui.theme.KinoColors
import com.yonn2222.zapp.ui.theme.KinoShapes
import org.koin.compose.koinInject

private val CARD_WIDTH = 88.dp

/** The picture of the active profile in the header of home. Is not there with only one profile. */
@Composable
fun ProfileButton(profiles: ProfileStore = koinInject()) {
	val allProfiles by profiles.profiles.collectAsState()
	val activeId by profiles.activeId.collectAsState()
	val active = allProfiles.find { it.id == activeId }
	val whoIsWatching = stringResource(R.string.who_is_watching)
	var isOpen by rememberSaveable { mutableStateOf(false) }

	if (active == null || allProfiles.size < 2) {
		return
	}

	Box(
		modifier = Modifier
			.size(48.dp)
			.kinoClickable(KinoShapes.Capsule, onClick = { isOpen = true })
			.semantics {
				contentDescription = whoIsWatching
				stateDescription = active.name
			},
		contentAlignment = Alignment.Center
	) {
		HeaderProfilePicture(active, Modifier.size(34.dp))
	}

	if (isOpen) {
		SwitchPanel(profiles, onDismiss = { isOpen = false })
	}
}

/** The place the picture of "Wer schaut?" moves to. */
@Composable
fun HeaderProfilePicture(profile: Profile, modifier: Modifier) {
	val headerPicturePlace = LocalHeaderPicturePlace.current

	DisposableEffect(Unit) { onDispose { headerPicturePlace.value = null } }
	ProfilePicture(profile.picture, modifier.onGloballyPositioned { headerPicturePlace.value = it.boundsInRoot() })
}

@Composable
fun SwitchPanel(profiles: ProfileStore, onDismiss: () -> Unit) {
	val allProfiles by profiles.profiles.collectAsState()
	val activeId by profiles.activeId.collectAsState()

	GlassPanel(stringResource(R.string.who_is_watching), onDismiss) {
		FlowRow(
			modifier = Modifier
				.fillMaxWidth()
				.padding(8.dp),
			horizontalArrangement = Arrangement.spacedBy(14.dp, Alignment.CenterHorizontally),
			verticalArrangement = Arrangement.spacedBy(18.dp)
		) {
			allProfiles.forEach { profile ->
				val isActive = profile.id == activeId

				ProfileCard(
					profile = profile,
					onClick = {
						onDismiss()
						profiles.request(profile.id)
					},
					width = CARD_WIDTH,
					isActive = isActive
				) {
					ProfilePicture(
						name = profile.picture,
						modifier = Modifier
							.size(76.dp)
							.then(if (isActive) Modifier.border(3.dp, KinoColors.Text, KinoShapes.Capsule) else Modifier)
					)
				}
			}
		}
	}
}

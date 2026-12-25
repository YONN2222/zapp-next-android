package com.yonn2222.zapp.ui.profiles

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.yonn2222.zapp.R
import com.yonn2222.zapp.data.profiles.MAX_PROFILES
import com.yonn2222.zapp.data.profiles.ProfileStore
import com.yonn2222.zapp.data.settings.AppSettings
import com.yonn2222.zapp.ui.components.HeaderPage
import com.yonn2222.zapp.ui.components.panel.GlassPanel
import com.yonn2222.zapp.ui.settings.SettingRow
import com.yonn2222.zapp.ui.settings.SwitchRow
import com.yonn2222.zapp.ui.theme.KinoColors
import com.yonn2222.zapp.ui.theme.KinoShapes
import org.koin.compose.koinInject

/** Create, change and delete profiles. */
@Composable
fun ProfilesScreen(
	onBackClick: () -> Unit,
	profiles: ProfileStore = koinInject(),
	settings: AppSettings = koinInject()
) {
	val allProfiles by profiles.profiles.collectAsState()
	val activeId by profiles.activeId.collectAsState()
	var editedId by rememberSaveable { mutableStateOf<String?>(null) }
	var isAdding by rememberSaveable { mutableStateOf(false) }
	var isChangingPin by rememberSaveable { mutableStateOf(false) }

	HeaderPage(stringResource(R.string.profiles), onBackClick) {
		items(allProfiles, key = { it.id }) { profile ->
			val facts = listOfNotNull(
				if (profile.id == activeId) stringResource(R.string.active_profile) else null,
				if (profile.isKids) stringResource(R.string.kids_profile) else null
			)

			SettingRow(
				title = profile.name,
				onClick = { editedId = profile.id },
				detail = facts.joinToString().ifEmpty { null },
				start = { ProfilePicture(profile.picture, Modifier.size(44.dp)) }
			)
		}
		if (allProfiles.size < MAX_PROFILES) {
			item {
				SettingRow(stringResource(R.string.add_profile), onClick = { isAdding = true }, start = { PlusIcon() })
			}
		}
		if (allProfiles.size > 1) {
			item { SwitchRow(stringResource(R.string.ask_at_start), settings.asksForProfile) }
		}
		if (allProfiles.any { it.isKids }) {
			item { SettingRow(stringResource(R.string.pin_change), onClick = { isChangingPin = true }) }
		}
	}

	if (isAdding) {
		val close = { isAdding = false }
		GlassPanel(stringResource(R.string.add_profile), close) { ProfileForm(null, profiles, close) }
	}
	if (isChangingPin) {
		val close = { isChangingPin = false }
		GlassPanel(stringResource(R.string.pin_change), close) { PinCreation(profiles.kidsPin, close) }
	}
	allProfiles.find { it.id == editedId }?.let { profile ->
		val close = { editedId = null }
		GlassPanel(stringResource(R.string.edit_profile), close) { ProfileForm(profile, profiles, close) }
	}
}

@Composable
private fun PlusIcon() {
	Box(
		modifier = Modifier
			.size(44.dp)
			.background(KinoColors.SelectedChoice, KinoShapes.Capsule),
		contentAlignment = Alignment.Center
	) {
		Icon(painterResource(R.drawable.lucide_plus), null, Modifier.size(22.dp))
	}
}

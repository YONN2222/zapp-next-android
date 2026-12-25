package com.yonn2222.zapp.ui.sync

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.yonn2222.zapp.R
import com.yonn2222.zapp.data.sync.FirstTime
import com.yonn2222.zapp.data.sync.LocalProfile
import com.yonn2222.zapp.data.sync.profileEntry
import com.yonn2222.zapp.data.sync.text
import com.yonn2222.zapp.ui.components.PrimaryButton
import com.yonn2222.zapp.ui.components.panel.PanelChoice
import com.yonn2222.zapp.ui.components.panel.PanelText

/** Shows the profiles of this device and of the cloud before they come together. */
@Composable
fun FirstTimeForm(firstTime: FirstTime, onConfirm: (onlyHere: Set<String>, chosenId: String?) -> Unit) {
	var onlyHere by remember { mutableStateOf(firstTime.onlyHere) }
	var chosenId by remember { mutableStateOf(firstTime.choices.firstOrNull()) }

	if (firstTime.choices.isNotEmpty()) {
		PanelText(stringResource(R.string.sync_choose_profile), Modifier.padding(bottom = 8.dp))
		firstTime.choices.forEach { fileId ->
			PanelChoice(firstTime.nameInFile(fileId), isSelected = fileId == chosenId, onClick = { chosenId = fileId })
		}
	}

	val localProfiles = firstTime.localProfiles
	val addedIds = firstTime.file.profiles.keys.filter { it !in firstTime.links.values && it !in firstTime.choices }
		.filter { firstTime.nameInFile(it).isNotEmpty() }

	if (localProfiles.isNotEmpty() || addedIds.isNotEmpty()) {
		PanelText(stringResource(R.string.sync_first_time), Modifier.padding(vertical = 8.dp))
	}
	localProfiles.forEach { profile ->
		val isSynced = profile.id !in onlyHere
		PanelChoice(
			text = profile.name,
			isSelected = isSynced,
			onClick = { onlyHere = if (isSynced) onlyHere + profile.id else onlyHere - profile.id },
			detail = stringResource(detailOf(profile, isSynced, isInCloud = profile.id in firstTime.links)),
			role = Role.Checkbox
		)
	}
	addedIds.forEach { fileId ->
		Column(Modifier.padding(vertical = 6.dp).semantics(mergeDescendants = true) {}) {
			PanelText(firstTime.nameInFile(fileId))
			PanelText(stringResource(R.string.sync_profile_added))
		}
	}

	PrimaryButton(
		text = stringResource(R.string.sync_start),
		icon = null,
		onClick = { onConfirm(onlyHere, chosenId) },
		modifier = Modifier
			.fillMaxWidth()
			.padding(top = 8.dp)
	)
}

private fun detailOf(profile: LocalProfile, isSynced: Boolean, isInCloud: Boolean): Int = when {
	!isSynced -> R.string.sync_profile_off
	isInCloud -> R.string.sync_profile_joined
	profile.isEmpty -> R.string.sync_profile_empty
	else -> R.string.sync_profile_new
}

/** @return an empty text if the profile was deleted */
private fun FirstTime.nameInFile(fileId: String): String =
	file.profiles[fileId]?.profileEntry?.value?.text("name").orEmpty()

package com.yonn2222.zapp.ui.profiles

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.maxLength
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.yonn2222.zapp.R
import com.yonn2222.zapp.data.profiles.MAX_PROFILE_NAME_LENGTH
import com.yonn2222.zapp.data.profiles.PROFILE_PICTURES
import com.yonn2222.zapp.data.profiles.Profile
import com.yonn2222.zapp.data.profiles.ProfileStore
import com.yonn2222.zapp.data.sync.SyncState
import com.yonn2222.zapp.ui.components.GlassTextField
import com.yonn2222.zapp.ui.components.PrimaryButton
import com.yonn2222.zapp.ui.components.kinoClickable
import com.yonn2222.zapp.ui.components.panel.PanelAction
import com.yonn2222.zapp.ui.components.panel.PanelText
import com.yonn2222.zapp.ui.settings.SwitchRow
import com.yonn2222.zapp.ui.theme.KinoColors
import com.yonn2222.zapp.ui.theme.KinoShapes
import com.yonn2222.zapp.ui.theme.KinoType
import org.koin.compose.koinInject

private const val SIMPLE_PICTURES = 8

/**
 * Content of the panel that creates or changes a profile.
 *
 * @param profile null for a new one
 * @param onDone closes the panel
 */
@Composable
fun ProfileForm(profile: Profile?, profiles: ProfileStore, onDone: () -> Unit) {
	val name = rememberTextFieldState(profile?.name.orEmpty())
	val activeProfileId by profiles.activeId.collectAsState()
	var picture by rememberSaveable { mutableStateOf(profile?.picture ?: profiles.nextPicture) }
	var isKids by rememberSaveable { mutableStateOf(false) }
	var isCreatingPin by rememberSaveable { mutableStateOf(false) }
	var isDeleting by rememberSaveable { mutableStateOf(false) }

	if (profile != null && isDeleting) {
		DeletionQuestion(
			profile = profile,
			onDelete = {
				onDone()
				profiles.delete(profile.id)
			},
			onCancel = { isDeleting = false }
		)
		return
	}

	val create = {
		profiles.create(name.text.toString(), picture, isKids)
		onDone()
	}
	if (isCreatingPin) {
		PinCreation(profiles.kidsPin, onCreated = create)
		return
	}

	val save = {
		if (profile != null) {
			profiles.update(profile.id, name.text.toString(), picture)
			onDone()
		} else if (isKids && !profiles.kidsPin.isSet.value) {
			isCreatingPin = true
		} else {
			create()
		}
	}

	Row(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
		ProfilePicture(picture, Modifier.size(56.dp))
		GlassTextField(
			state = name,
			placeholder = stringResource(R.string.profile_name),
			onSubmit = {},
			inputTransformation = InputTransformation.maxLength(MAX_PROFILE_NAME_LENGTH)
		)
	}
	PictureChoice(stringResource(R.string.avatar_simple), PROFILE_PICTURES.take(SIMPLE_PICTURES), picture) { picture = it }
	PictureChoice(stringResource(R.string.avatar_characters), PROFILE_PICTURES.drop(SIMPLE_PICTURES), picture) { picture = it }
	if (profile == null) {
		SwitchRow(
			title = stringResource(R.string.kids_profile),
			isOn = isKids,
			onClick = { isKids = !isKids },
			detail = stringResource(R.string.kids_profile_description)
		)
	}
	PrimaryButton(
		text = stringResource(R.string.save),
		icon = null,
		onClick = save,
		modifier = Modifier
			.fillMaxWidth()
			.padding(vertical = 8.dp),
		isEnabled = name.text.isNotBlank()
	)

	if (profile != null && profile.id != activeProfileId) {
		PanelAction(
			text = stringResource(R.string.switch_to_profile),
			icon = R.drawable.lucide_arrow_right,
			onClick = {
				onDone()
				profiles.activate(profile.id)
			}
		)
	}
	if (profile != null && profiles.canDelete(profile.id)) {
		PanelAction(
			text = stringResource(R.string.delete_profile),
			icon = R.drawable.lucide_trash_2,
			onClick = { isDeleting = true },
			isDestructive = true
		)
	}
}

@Composable
private fun PictureChoice(title: String, pictures: List<String>, selectedPicture: String, onPick: (String) -> Unit) {
	Text(
		text = title,
		modifier = Modifier
			.padding(start = 12.dp, top = 12.dp, bottom = 6.dp)
			.semantics { heading() },
		color = KinoColors.TextSecondary,
		style = KinoType.Meta
	)
	FlowRow(
		modifier = Modifier.padding(horizontal = 8.dp),
		horizontalArrangement = Arrangement.spacedBy(10.dp),
		verticalArrangement = Arrangement.spacedBy(10.dp)
	) {
		pictures.forEach { picture ->
			val isSelected = picture == selectedPicture

			Box(
				Modifier
					.kinoClickable(KinoShapes.Capsule, Role.RadioButton, onClick = { onPick(picture) })
					.semantics { selected = isSelected }
			) {
				ProfilePicture(
					name = picture,
					modifier = Modifier
						.size(52.dp)
						.then(if (isSelected) Modifier.border(3.dp, KinoColors.Text, KinoShapes.Capsule) else Modifier),
					contentDescription = stringResource(profilePictures.getValue(picture).label)
				)
			}
		}
	}
}

@Composable
private fun DeletionQuestion(
	profile: Profile,
	onDelete: () -> Unit,
	onCancel: () -> Unit,
	syncState: SyncState = koinInject()
) {
	PanelText(stringResource(R.string.delete_profile_question, profile.name), Modifier.padding(bottom = 8.dp))
	if (syncState.isSynced(profile.id)) {
		PanelText(stringResource(R.string.sync_deleted_everywhere), Modifier.padding(bottom = 8.dp))
	}
	PanelAction(stringResource(R.string.delete_profile), R.drawable.lucide_trash_2, onDelete, isDestructive = true)
	PanelAction(stringResource(R.string.cancel), R.drawable.lucide_x, onCancel)
}

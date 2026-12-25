package com.yonn2222.zapp.ui.backup

import android.content.ActivityNotFoundException
import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts.CreateDocument
import androidx.activity.result.contract.ActivityResultContracts.OpenDocument
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.yonn2222.zapp.R
import com.yonn2222.zapp.data.backup.BackupChange
import com.yonn2222.zapp.data.profiles.Profile
import com.yonn2222.zapp.data.profiles.ProfileStore
import com.yonn2222.zapp.ui.components.GlassButton
import com.yonn2222.zapp.ui.components.HeaderPage
import com.yonn2222.zapp.ui.components.PrimaryButton
import com.yonn2222.zapp.ui.components.panel.GlassPanel
import com.yonn2222.zapp.ui.components.panel.PanelAction
import com.yonn2222.zapp.ui.components.panel.PanelChoice
import com.yonn2222.zapp.ui.components.panel.PanelText
import com.yonn2222.zapp.ui.profiles.PinCreation
import com.yonn2222.zapp.ui.settings.SettingRow
import com.yonn2222.zapp.ui.sync.SyncSection
import com.yonn2222.zapp.ui.television.settingWidth
import com.yonn2222.zapp.ui.theme.KinoColors
import com.yonn2222.zapp.ui.theme.KinoSpacing
import com.yonn2222.zapp.ui.theme.KinoType
import com.yonn2222.zapp.ui.theme.isTelevision
import org.joda.time.LocalDate
import org.koin.androidx.compose.koinViewModel
import org.koin.compose.koinInject

/** Saves everything of the profiles in one file and reads such a file again. */
@Composable
fun BackupScreen(
	onBackClick: () -> Unit,
	viewModel: BackupViewModel = koinViewModel(),
	profiles: ProfileStore = koinInject()
) {
	val allProfiles by profiles.profiles.collectAsState()
	val panel by viewModel.panel.collectAsState()
	// null for all of them
	var profileId by rememberSaveable { mutableStateOf<String?>(null) }

	val fileToSave = rememberLauncherForActivityResult(CreateDocument("application/json")) { uri ->
		uri?.let { viewModel.save(it, profileId) }
	}
	val fileToRead = rememberLauncherForActivityResult(OpenDocument()) { uri -> uri?.let(viewModel::read) }

	/** Not every device has an app for files. */
	fun openFileDialog(open: () -> Unit) {
		try {
			open()
		} catch (_: ActivityNotFoundException) {
			viewModel.showMessage(R.string.backup_no_file_app)
		}
	}

	val canUseFiles = hasFileApp()

	HeaderPage(stringResource(R.string.backup_and_sync), onBackClick) {
		item {
			DescriptionText(if (canUseFiles) R.string.backup_description else R.string.backup_only_sync)
		}
		if (canUseFiles) item {
			if (allProfiles.size > 1) {
				ProfileRow(allProfiles, profileId, onPick = { profileId = it })
			}
			Column(
				modifier = Modifier
					.padding(horizontal = KinoSpacing.PageMargin, vertical = 16.dp)
					.settingWidth(),
				verticalArrangement = Arrangement.spacedBy(10.dp)
			) {
				PrimaryButton(
					text = stringResource(R.string.backup_save),
					icon = null,
					onClick = { openFileDialog { fileToSave.launch("Zapp-${LocalDate.now()}.json") } },
					modifier = Modifier.fillMaxWidth()
				)
				GlassButton(
					text = stringResource(R.string.backup_load),
					icon = null,
					// some apps for files do not know that it is JSON
					onClick = { openFileDialog { fileToRead.launch(arrayOf("*/*")) } },
					modifier = Modifier.fillMaxWidth()
				)
			}
		}
		item { SyncSection() }
	}

	panel?.let { openPanel ->
		GlassPanel(stringResource(R.string.backup), viewModel::close) {
			when (openPanel) {
				is BackupPanel.Question -> {
					openPanel.changes.forEach { ChangeText(it) }
					PrimaryButton(
						text = stringResource(R.string.backup_add),
						icon = null,
						onClick = { viewModel.import(openPanel) },
						modifier = Modifier.fillMaxWidth()
					)
				}

				is BackupPanel.NewPin -> PinCreation(profiles.kidsPin) { viewModel.import(openPanel.question) }

				is BackupPanel.Message -> {
					PanelText(stringResource(openPanel.text), Modifier.padding(bottom = 8.dp))
					PanelAction(stringResource(R.string.close), R.drawable.lucide_x, viewModel::close)
				}
			}
		}
	}
}

@Composable
private fun DescriptionText(@StringRes text: Int) {
	Text(
		text = stringResource(text),
		modifier = Modifier.padding(horizontal = KinoSpacing.PageMargin, vertical = 8.dp),
		color = KinoColors.TextSecondary,
		style = KinoType.Body
	)
}

/** Google TV has none, instead a part of the system only says that something is missing. */
@Composable
private fun hasFileApp(): Boolean {
	if (!isTelevision()) return true
	val packageManager = LocalContext.current.packageManager

	return remember {
		val intent = Intent(Intent.ACTION_CREATE_DOCUMENT).setType("application/json")
		val app = packageManager.resolveActivity(intent, 0)?.activityInfo?.packageName
		app != null && "stub" !in app
	}
}

@Composable
private fun ProfileRow(profiles: List<Profile>, selectedId: String?, onPick: (String?) -> Unit) {
	val all = stringResource(R.string.all_profiles)
	var isOpen by rememberSaveable { mutableStateOf(false) }

	SettingRow(
		title = stringResource(R.string.profiles),
		onClick = { isOpen = true },
		detail = profiles.find { it.id == selectedId }?.name ?: all
	)

	if (isOpen) {
		val pick = { id: String? ->
			isOpen = false
			onPick(id)
		}

		GlassPanel(stringResource(R.string.profiles), onDismiss = { isOpen = false }) {
			PanelChoice(all, isSelected = selectedId == null, onClick = { pick(null) })
			profiles.forEach { profile ->
				PanelChoice(profile.name, isSelected = profile.id == selectedId, onClick = { pick(profile.id) })
			}
		}
	}
}

/** One profile of the file and what is new in it. */
@Composable
private fun ChangeText(change: BackupChange) {
	val action = if (change.target == null) R.string.backup_new_profile else R.string.backup_known_profile

	Column(
		Modifier
			.padding(vertical = 8.dp)
			.semantics(mergeDescendants = true) {}
	) {
		Text(change.profile.name, Modifier.padding(horizontal = 12.dp), style = KinoType.Button)
		PanelText(stringResource(action))
		PanelText(stringResource(R.string.backup_numbers, change.newSaved, change.newProgress, change.newHistory))
	}
}

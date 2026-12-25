package com.yonn2222.zapp.ui.sync

import android.text.format.DateUtils
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import com.yonn2222.zapp.R
import com.yonn2222.zapp.data.profiles.ProfileStore
import com.yonn2222.zapp.data.sync.StoredAccount
import com.yonn2222.zapp.data.sync.SyncProblem
import com.yonn2222.zapp.ui.components.GlassButton
import com.yonn2222.zapp.ui.components.PrimaryButton
import com.yonn2222.zapp.ui.settings.SettingRow
import com.yonn2222.zapp.ui.settings.SettingsHeading
import com.yonn2222.zapp.ui.settings.SwitchRow
import com.yonn2222.zapp.ui.television.settingWidth
import com.yonn2222.zapp.ui.theme.KinoColors
import com.yonn2222.zapp.ui.theme.KinoSpacing
import com.yonn2222.zapp.ui.theme.KinoType
import org.koin.androidx.compose.koinViewModel
import org.koin.compose.koinInject

/** Part of the page "Sicherung": connects the app with the cloud of the user. */
@Composable
fun SyncSection(viewModel: SyncViewModel = koinViewModel(), profiles: ProfileStore = koinInject()) {
	val account by viewModel.state.account.value.collectAsState()
	val panel by viewModel.panel.collectAsState()

	SettingsHeading(stringResource(R.string.sync))
	SyncText(stringResource(R.string.sync_description))
	SyncText(stringResource(R.string.sync_not_encrypted))

	val connected = account
	if (connected == null) {
		ConnectRows(viewModel)
	} else {
		Connection(connected, viewModel)
		ProfileSwitches(viewModel, profiles)
	}

	panel?.let { SyncPanels(it, viewModel) }
}

@Composable
private fun ConnectRows(viewModel: SyncViewModel) {
	SettingRow(stringResource(R.string.sync_nextcloud), onClick = { viewModel.open(SyncPanel.NextcloudForm) })
	SettingRow(stringResource(R.string.sync_webdav), onClick = { viewModel.open(SyncPanel.WebDavForm) })
}

@Composable
private fun Connection(account: StoredAccount, viewModel: SyncViewModel) {
	val isRunning by viewModel.isRunning.collectAsState()
	val problem by viewModel.state.problem.value.collectAsState()
	val lastSyncAt by viewModel.state.lastSyncAt.value.collectAsState()

	Text(
		text = stringResource(R.string.sync_connected, account.name, account.folderUrl.toUri().host.orEmpty()),
		modifier = Modifier.padding(horizontal = KinoSpacing.PageMargin, vertical = 8.dp),
		style = KinoType.Button
	)
	Column(Modifier.semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite }) {
		val shownProblem = problem
		when {
			isRunning -> SyncText(stringResource(R.string.sync_running))
			shownProblem != null -> SyncText(stringResource(shownProblem.text))
		}
		if (lastSyncAt > 0 && !isRunning) {
			val time = DateUtils.getRelativeTimeSpanString(lastSyncAt, System.currentTimeMillis(), DateUtils.MINUTE_IN_MILLIS)
			SyncText(stringResource(R.string.sync_last, time))
		}
	}

	Column(
		modifier = Modifier
			.padding(horizontal = KinoSpacing.PageMargin, vertical = 16.dp)
			.settingWidth(),
		verticalArrangement = Arrangement.spacedBy(10.dp)
	) {
		PrimaryButton(
			text = stringResource(R.string.sync_now),
			icon = null,
			onClick = { if (!isRunning) viewModel.syncNow() },
			modifier = Modifier.fillMaxWidth()
		)
		if (problem == SyncProblem.SignIn || problem == SyncProblem.KeyStore) {
			val form = if (account.nextcloudUrl == null) SyncPanel.WebDavForm else SyncPanel.NextcloudForm
			GlassButton(stringResource(R.string.sync_sign_in_again), null, { viewModel.open(form) }, Modifier.fillMaxWidth())
		}
		GlassButton(
			text = stringResource(R.string.sync_disconnect),
			icon = null,
			onClick = { viewModel.open(SyncPanel.Disconnect) },
			modifier = Modifier.fillMaxWidth()
		)
	}
}

@Composable
private fun ProfileSwitches(viewModel: SyncViewModel, profiles: ProfileStore) {
	val allProfiles by profiles.profiles.collectAsState()
	val onlyHere by viewModel.state.onlyHere.value.collectAsState()

	// with a single one it is the same as not to connect at all, unless it is already switched off
	if (allProfiles.size > 1 || onlyHere.isNotEmpty()) {
		allProfiles.forEach { profile ->
			val isSynced = profile.id !in onlyHere
			SwitchRow(
				title = profile.name,
				isOn = isSynced,
				onClick = { viewModel.setSynced(profile.id, !isSynced) },
				detail = stringResource(if (isSynced) R.string.sync_profile_on else R.string.sync_profile_off)
			)
		}
	}
}

@Composable
private fun SyncText(text: String) {
	Text(
		text = text,
		modifier = Modifier.padding(horizontal = KinoSpacing.PageMargin, vertical = 4.dp),
		color = KinoColors.TextSecondary,
		style = KinoType.Body
	)
}

@get:StringRes
val SyncProblem.text: Int
	get() = when (this) {
		SyncProblem.Offline -> R.string.sync_offline
		SyncProblem.Certificate -> R.string.sync_certificate
		SyncProblem.SignIn -> R.string.sync_refused
		SyncProblem.Address -> R.string.sync_wrong_address
		SyncProblem.Broken -> R.string.sync_broken
		SyncProblem.Newer -> R.string.sync_newer
		SyncProblem.TooLarge -> R.string.sync_too_large
		SyncProblem.AlmostTooLarge -> R.string.sync_almost_too_large
		SyncProblem.NoVersions -> R.string.sync_no_versions
		SyncProblem.Busy -> R.string.sync_busy
		SyncProblem.Full -> R.string.sync_full
		SyncProblem.TooManyProfiles -> R.string.sync_too_many_profiles
		SyncProblem.KeyStore -> R.string.sync_no_key
		SyncProblem.Server -> R.string.sync_server
	}

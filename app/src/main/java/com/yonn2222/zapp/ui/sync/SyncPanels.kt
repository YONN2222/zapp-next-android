package com.yonn2222.zapp.ui.sync

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.yonn2222.zapp.R
import com.yonn2222.zapp.ui.components.GlassTextField
import com.yonn2222.zapp.ui.components.PrimaryButton
import com.yonn2222.zapp.ui.components.panel.GlassPanel
import com.yonn2222.zapp.ui.components.panel.PanelAction
import com.yonn2222.zapp.ui.components.panel.PanelText
import com.yonn2222.zapp.ui.theme.isTelevision
import com.yonn2222.zapp.util.IntentHelper

@Composable
fun SyncPanels(panel: SyncPanel, viewModel: SyncViewModel) {
	val title = if (panel == SyncPanel.Disconnect) R.string.sync_disconnect else R.string.sync

	// a new one every time, so its first button gets the focus of a remote control
	key(panel) {
		GlassPanel(stringResource(title), viewModel::close) {
			when (panel) {
				SyncPanel.NextcloudForm -> NextcloudForm(viewModel::connectNextcloud)
				SyncPanel.WebDavForm -> WebDavForm(viewModel::connectWebDav)
				SyncPanel.Connecting -> {
					PanelText(stringResource(R.string.sync_connecting))
					CancelAction(viewModel::close)
				}

				is SyncPanel.SignIn -> {
					SignIn(panel.loginUrl)
					CancelAction(viewModel::close)
				}

				is SyncPanel.Profiles -> FirstTimeForm(panel.firstTime) { onlyHere, chosenId ->
					viewModel.confirm(panel, onlyHere, chosenId)
				}

				SyncPanel.Disconnect -> DisconnectQuestion(viewModel::disconnect)
				is SyncPanel.Failure -> {
					PanelText(stringResource(panel.problem.text), Modifier.padding(bottom = 8.dp))
					PanelAction(stringResource(R.string.close), R.drawable.lucide_x, viewModel::close)
				}
			}
		}
	}
}

@Composable
private fun CancelAction(onClick: () -> Unit) =
	PanelAction(stringResource(R.string.cancel), R.drawable.lucide_x, onClick)

@Composable
private fun NextcloudForm(onConnect: (String) -> Unit) {
	val address = rememberTextFieldState()
	val focusRequester = remember { FocusRequester() }
	val connectIfFilled = { if (address.text.isNotBlank()) onConnect(address.text.toString()) }

	LaunchedEffect(Unit) { focusRequester.requestFocus() }
	PanelText(stringResource(R.string.sync_nextcloud_description), Modifier.padding(bottom = 8.dp))
	GlassTextField(
		state = address,
		placeholder = stringResource(R.string.sync_address),
		onSubmit = connectIfFilled,
		modifier = Modifier.focusRequester(focusRequester),
		keyboardType = KeyboardType.Uri
	)
	ConnectButton(isEnabled = address.text.isNotBlank(), onClick = connectIfFilled)
}

@Composable
private fun WebDavForm(onConnect: (String, String, String) -> Unit) {
	val address = rememberTextFieldState()
	val name = rememberTextFieldState()
	// not saveable, the password must not be written anywhere
	val password = remember { TextFieldState() }
	val focusRequester = remember { FocusRequester() }
	val isFilled = listOf(address, name, password).all { it.text.isNotBlank() }
	val connectIfFilled = {
		if (isFilled) onConnect(address.text.toString(), name.text.toString(), password.text.toString())
	}

	LaunchedEffect(Unit) { focusRequester.requestFocus() }
	PanelText(stringResource(R.string.sync_webdav_description), Modifier.padding(bottom = 8.dp))
	GlassTextField(
		state = address,
		placeholder = stringResource(R.string.sync_folder_address),
		onSubmit = {},
		modifier = Modifier.focusRequester(focusRequester),
		imeAction = ImeAction.Next,
		keyboardType = KeyboardType.Uri
	)
	GlassTextField(name, stringResource(R.string.sync_user), onSubmit = {}, imeAction = ImeAction.Next)
	GlassTextField(
		state = password,
		placeholder = stringResource(R.string.sync_password),
		onSubmit = connectIfFilled,
		isSecret = true
	)
	ConnectButton(isFilled, connectIfFilled)
}

@Composable
private fun ConnectButton(isEnabled: Boolean, onClick: () -> Unit) {
	PrimaryButton(
		text = stringResource(R.string.sync_connect),
		icon = null,
		onClick = onClick,
		modifier = Modifier
			.fillMaxWidth()
			.padding(top = 8.dp),
		isEnabled = isEnabled
	)
}

/** A television has no browser, there another device opens the page. */
@Composable
private fun ColumnScope.SignIn(loginUrl: String) {
	val context = LocalContext.current
	val qrCode = remember(loginUrl) { createQrCode(loginUrl) }

	if (isTelevision() && qrCode != null) {
		PanelText(stringResource(R.string.sync_scan), Modifier.padding(bottom = 8.dp))
		QrCodePicture(qrCode, Modifier.align(Alignment.CenterHorizontally))
	} else {
		PanelText(stringResource(R.string.sync_sign_in), Modifier.padding(bottom = 8.dp))
		PrimaryButton(
			text = stringResource(R.string.sync_open_page),
			icon = R.drawable.lucide_external_link,
			onClick = { IntentHelper.openUrl(context, loginUrl) },
			modifier = Modifier.fillMaxWidth()
		)
	}
}

@Composable
private fun QrCodePicture(modules: List<BooleanArray>, modifier: Modifier) {
	val description = stringResource(R.string.sync_qr_code)

	Canvas(
		modifier
			.background(Color.White)
			// the standard wants an empty border
			.padding(16.dp)
			.size(244.dp)
			.semantics { contentDescription = description }
	) {
		// whole pixels, otherwise there are thin lines between the modules
		val moduleSize = (size.width / QR_SIZE).toInt().toFloat()
		val border = (size.width - moduleSize * QR_SIZE) / 2

		modules.forEachIndexed { row, line ->
			line.forEachIndexed { column, isDark ->
				if (isDark) {
					val place = Offset(border + column * moduleSize, border + row * moduleSize)
					drawRect(Color.Black, place, Size(moduleSize, moduleSize))
				}
			}
		}
	}
}

@Composable
private fun DisconnectQuestion(onDisconnect: (deletesFile: Boolean) -> Unit) {
	PanelText(stringResource(R.string.sync_disconnect_question), Modifier.padding(bottom = 8.dp))
	PanelAction(stringResource(R.string.sync_keep_file), R.drawable.lucide_check, onClick = { onDisconnect(false) })
	PanelAction(
		text = stringResource(R.string.sync_delete_file),
		icon = R.drawable.lucide_trash_2,
		onClick = { onDisconnect(true) },
		isDestructive = true
	)
}

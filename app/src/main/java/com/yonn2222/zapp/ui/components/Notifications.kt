package com.yonn2222.zapp.ui.components

import android.Manifest
import android.os.Build
import androidx.activity.ComponentActivity
import androidx.activity.compose.LocalActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts.RequestPermission
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.core.app.NotificationManagerCompat
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.yonn2222.zapp.R
import com.yonn2222.zapp.data.settings.AppSettings
import com.yonn2222.zapp.ui.components.panel.PanelAction
import com.yonn2222.zapp.ui.components.panel.PanelText
import com.yonn2222.zapp.util.IntentHelper
import org.koin.compose.koinInject

/** @return asks the user for the permission, does nothing if that is not necessary or not possible any more */
@Composable
fun rememberNotificationRequest(): () -> Unit {
	val request = rememberLauncherForActivityResult(RequestPermission()) {}

	return {
		if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
			request.launch(Manifest.permission.POST_NOTIFICATIONS)
		}
	}
}

/** Also changes when the user comes back from the settings of the system. */
@Composable
fun areNotificationsOn(): Boolean {
	val context = LocalContext.current
	val manager = remember(context) { NotificationManagerCompat.from(context) }
	var isOn by remember { mutableStateOf(manager.areNotificationsEnabled()) }

	// a panel is a window of its own and would not notice that the user comes back
	LifecycleResumeEffect(manager, lifecycleOwner = LocalActivity.current as ComponentActivity) {
		isOn = manager.areNotificationsEnabled()
		onPauseOrDispose {}
	}

	return isOn
}

/** What a panel says after something was switched on that needs notifications. */
@Composable
fun NotificationHint(text: String, settings: AppSettings = koinInject()) {
	val context = LocalContext.current

	if (areNotificationsOn()) {
		PanelText(text)
	} else {
		PanelText(stringResource(R.string.notifications_off_hint))
		if (!settings.isKids) {
			PanelAction(
				text = stringResource(R.string.notifications_open_settings),
				icon = R.drawable.lucide_settings,
				onClick = { IntentHelper.openNotificationSettings(context) }
			)
		}
	}
}

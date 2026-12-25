package com.yonn2222.zapp.player.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.yonn2222.zapp.R
import com.yonn2222.zapp.player.Casting
import com.yonn2222.zapp.player.Player
import com.yonn2222.zapp.ui.components.panel.GlassPanel
import com.yonn2222.zapp.ui.components.panel.PanelAction
import com.yonn2222.zapp.ui.components.panel.PanelText
import com.yonn2222.zapp.ui.theme.KinoColors
import com.yonn2222.zapp.ui.theme.KinoType
import kotlinx.coroutines.flow.drop

/** Devices to play on, or the one that plays now. Closes itself when the device is connected. */
@Composable
fun CastPanel(casting: Casting, onDismiss: () -> Unit) {
	val session by casting.session.collectAsState()

	LaunchedEffect(casting) {
		casting.session.drop(1).collect { onDismiss() }
	}

	GlassPanel(stringResource(R.string.player_cast), onDismiss) {
		val deviceName = session?.deviceName

		if (deviceName == null) {
			DeviceList(casting)
		} else {
			PanelText(stringResource(R.string.cast_playing_on, deviceName), Modifier.padding(bottom = 8.dp))
			PanelAction(stringResource(R.string.cast_stop), R.drawable.lucide_x, casting::disconnect)
		}
	}
}

@Composable
private fun DeviceList(casting: Casting) {
	val devices by casting.devices.collectAsState()
	val connecting = devices.find { it.isConnecting }

	DisposableEffect(casting) {
		casting.startSearch()
		onDispose { casting.stopSearch() }
	}

	if (connecting != null) {
		LoadingLine(stringResource(R.string.cast_connecting, connecting.name))
	} else {
		devices.forEach { device ->
			PanelAction(device.name, R.drawable.lucide_tv, onClick = { casting.connect(device) })
		}
		LoadingLine(stringResource(R.string.cast_search))
	}
	PanelText(stringResource(R.string.cast_privacy), Modifier.padding(top = 4.dp, bottom = 8.dp))
}

/** @return name of the device that plays instead of this one */
@Composable
fun televisionName(player: Player): String? {
	val casting = player.casting ?: return null
	return casting.session.collectAsState().value?.deviceName
}

/** In place of the picture. */
@Composable
fun PlayingOnTelevision(name: String, modifier: Modifier) {
	Column(modifier, Arrangement.spacedBy(12.dp), Alignment.CenterHorizontally) {
		Icon(painterResource(R.drawable.lucide_cast), null, Modifier.size(48.dp), tint = KinoColors.TextSecondary)
		Text(stringResource(R.string.cast_playing_on, name), style = KinoType.ListTitle)
	}
}

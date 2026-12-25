package com.yonn2222.zapp.ui.settings

import androidx.annotation.DrawableRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.yonn2222.zapp.R
import com.yonn2222.zapp.data.catalog.ChannelFilter
import com.yonn2222.zapp.data.catalog.ChannelTable
import com.yonn2222.zapp.data.settings.AppSettings
import com.yonn2222.zapp.ui.components.channelLogos
import com.yonn2222.zapp.ui.components.kinoClickable
import com.yonn2222.zapp.ui.components.panel.PanelText
import com.yonn2222.zapp.ui.television.indentedSetting
import com.yonn2222.zapp.ui.theme.KinoShapes
import com.yonn2222.zapp.ui.theme.KinoSpacing
import org.koin.compose.koinInject

private const val DIMMED = 0.45f

/** Every Mediathek with its channels below it. This is the one place that switches them off everywhere. */
@Composable
fun BroadcastersScreen(
	onBackClick: () -> Unit,
	settings: AppSettings = koinInject(),
	table: ChannelTable = koinInject()
) {
	val order by settings.broadcasters.value.collectAsState()
	val channelsOff by settings.channelsOff.value.collectAsState()
	val filter = ChannelFilter(table, order, channelsOff)
	val defaults = table.mediatheken.map { it.key }
	val mediatheken = order.allKeys(defaults).map { key -> table.mediatheken.first { it.key == key } }

	ResettablePage(
		title = R.string.broadcasters,
		onBackClick = onBackClick,
		onReset = {
			settings.broadcasters.reset()
			settings.channelsOff.reset()
		}
	) {
		item {
			PanelText(
				stringResource(R.string.channel_off_everywhere),
				Modifier.padding(horizontal = KinoSpacing.PageMargin - 12.dp, vertical = 8.dp)
			)
		}
		mediatheken.forEachIndexed { index, mediathek ->
			val key = mediathek.key
			val isOn = key !in order.hiddenKeys

			item(key = key) {
				BroadcasterRow(
					name = mediathek.name,
					logo = channelLogos[mediathek.channels.first().key],
					isOn = isOn,
					isEnabled = !isOn || filter.canSwitchOffMediathek(key),
					onClick = { settings.broadcasters.set(order.toggle(key)) },
					modifier = Modifier
						.animateItem()
						.padding(top = 16.dp),
					onMoveUpClick = { settings.broadcasters.set(order.moveBy(key, -1, defaults)) }.takeIf { index > 0 }
				)
			}
			// a single channel would say the same as its Mediathek
			items(mediathek.channels.takeIf { it.size > 1 }.orEmpty(), key = { "$key:${it.key}" }) { channel ->
				val isChannelOn = channel.key !in channelsOff

				BroadcasterRow(
					name = channel.name,
					logo = channelLogos[channel.key],
					isOn = isChannelOn,
					isEnabled = isOn && (!isChannelOn || filter.canSwitchOffChannel(channel.key)),
					onClick = {
						settings.channelsOff.set(if (isChannelOn) channelsOff + channel.key else channelsOff - channel.key)
					},
					modifier = Modifier
						.animateItem()
						.indentedSetting(24.dp)
				)
			}
		}
	}
}

/** @param onMoveUpClick null for channels and for the first Mediathek */
@Composable
private fun BroadcasterRow(
	name: String,
	@DrawableRes logo: Int?,
	isOn: Boolean,
	isEnabled: Boolean,
	onClick: () -> Unit,
	modifier: Modifier,
	onMoveUpClick: (() -> Unit)? = null
) {
	Box(modifier.alpha(if (isEnabled) 1f else DIMMED)) {
		SwitchRow(
			title = name,
			isOn = isOn,
			onClick = onClick,
			isEnabled = isEnabled,
			start = {
				Box(Modifier.size(width = 44.dp, height = 24.dp)) {
					logo?.let { Image(painterResource(it), null, Modifier.fillMaxSize()) }
				}
			},
			beforeSwitch = { onMoveUpClick?.let { MoveUpButton(name, it) } }
		)
	}
}

@Composable
private fun MoveUpButton(name: String, onClick: () -> Unit) {
	Box(
		modifier = Modifier
			.size(48.dp)
			.kinoClickable(KinoShapes.Capsule, onClick = onClick),
		contentAlignment = Alignment.Center
	) {
		Icon(
			painter = painterResource(R.drawable.lucide_arrow_up),
			contentDescription = stringResource(R.string.move_entry_up, name),
			modifier = Modifier.size(20.dp)
		)
	}
}

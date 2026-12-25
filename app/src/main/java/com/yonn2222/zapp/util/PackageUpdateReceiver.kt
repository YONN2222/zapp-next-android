package com.yonn2222.zapp.util

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.yonn2222.zapp.ZappApplication

class PackageUpdateReceiver : BroadcastReceiver() {

	override fun onReceive(context: Context, intent: Intent) {
		if (Intent.ACTION_MY_PACKAGE_REPLACED == intent.action) {
			val app = context.applicationContext as ZappApplication
			app.channelRepository.deleteCachedChannelInfos()

			ShortcutHelper.deleteShortcutsNotInChannelList(
				context,
				app.channelRepository.allChannels
			)
		}
	}

}

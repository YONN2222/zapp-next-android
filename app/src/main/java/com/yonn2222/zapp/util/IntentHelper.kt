package com.yonn2222.zapp.util

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.core.net.toUri
import com.yonn2222.zapp.R

object IntentHelper {

	/**
	 * Open the given url in a new (external) activity. If no app is found
	 * that can handle this intent, a system chooser is shown.
	 *
	 * @param context
	 * @param url
	 */
	@JvmStatic
	fun openUrl(context: Context, url: String) {
		val browserIntent = Intent(Intent.ACTION_VIEW, url.toUri())

		try {
			context.startActivity(browserIntent)
		} catch (e: ActivityNotFoundException) {
			context.startActivity(
				Intent.createChooser(
					browserIntent,
					context.getString(R.string.action_open)
				)
			)
		}
	}

	/**
	 * Shares the given url as plain text (e.g. for messengers, some players, browsers, etc.).
	 */
	fun shareLink(context: Context, url: String, title: String) {
		val playVideoIntent = Intent(Intent.ACTION_SEND).apply {
			type = "text/plain"
			putExtra(Intent.EXTRA_SUBJECT, title)
			putExtra(Intent.EXTRA_TEXT, url)
			putExtra(Intent.EXTRA_TITLE, title)
		}

		context.startActivity(
			Intent.createChooser(playVideoIntent, context.getString(R.string.action_share))
		)
	}

	/** Android 6 and 7 only have one page for the whole app. */
	fun openNotificationSettings(context: Context) {
		val intent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
			Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
				.putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
		} else {
			Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, "package:${context.packageName}".toUri())
		}

		context.startActivity(intent)
	}

	fun playVideo(context: Context, url: String, title: String) {
		val playVideoIntent = Intent(Intent.ACTION_VIEW).apply {
			setDataAndType(url.toUri(), "video/*")
			putExtra(Intent.EXTRA_TITLE, title)
		}

		context.startActivity(
			Intent.createChooser(playVideoIntent, context.getString(R.string.action_open))
		)
	}

}

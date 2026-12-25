package com.yonn2222.zapp.ui.history

import android.content.Context
import com.yonn2222.zapp.R

fun watchedTime(context: Context, seconds: Int): String {
	val minutes = seconds / 60

	return when {
		minutes < 60 -> context.getString(R.string.minutes, minutes)
		minutes % 60 == 0 -> context.getString(R.string.hours, minutes / 60)
		else -> context.getString(R.string.hours_minutes, minutes / 60, minutes % 60)
	}
}

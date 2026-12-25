package com.yonn2222.zapp.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import com.yonn2222.zapp.R
import com.yonn2222.zapp.data.personal.daysLeft
import org.joda.time.DateTime

/** "Noch 3 Tage", null as long as there is more than a week left. */
@Composable
fun expiryText(availableUntil: DateTime?): String? {
	val days = daysLeft(availableUntil) ?: return null

	return if (days == 0) stringResource(R.string.last_day) else pluralStringResource(R.plurals.days_left, days, days)
}

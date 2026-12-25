package com.yonn2222.zapp.player

import android.content.Context
import android.content.pm.PackageManager
import com.google.android.gms.common.ConnectionResult
import com.google.android.gms.common.GoogleApiAvailability
import com.yonn2222.zapp.data.settings.AppSettings

/** @return null on a television and on devices without Google Play services */
fun createCasting(context: Context, settings: AppSettings): Casting? {
	val isTelevision = context.packageManager.hasSystemFeature(PackageManager.FEATURE_LEANBACK)
	val hasPlayServices =
		GoogleApiAvailability.getInstance().isGooglePlayServicesAvailable(context) == ConnectionResult.SUCCESS

	return if (hasPlayServices && !isTelevision) GoogleCasting(context, settings) else null
}

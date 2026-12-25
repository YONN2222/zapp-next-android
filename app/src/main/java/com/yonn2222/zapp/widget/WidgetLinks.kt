package com.yonn2222.zapp.widget

import android.net.Uri

private const val SCHEME = "zapp"
private const val STARTED = "started"
private const val CHANNEL = "channel"
private const val ID = "id"

/** What a tap on a widget opens. */
sealed interface WidgetLink {

	/** Goes on playing a started video. @param id library id */
	data class Started(val id: String) : WidgetLink

	/** @param id of a live channel */
	data class Channel(val id: String) : WidgetLink

	val uri: Uri
		get() {
			val (host, id) = when (this) {
				is Started -> STARTED to id
				is Channel -> CHANNEL to id
			}
			return Uri.Builder().scheme(SCHEME).authority(host).appendQueryParameter(ID, id).build()
		}
}

/** @return null for everything that is not a link of a widget, other apps can send anything */
fun parseWidgetLink(uri: Uri?): WidgetLink? {
	if (uri == null || !uri.isHierarchical || uri.scheme != SCHEME) {
		return null
	}
	val id = uri.getQueryParameter(ID)
	if (id.isNullOrEmpty()) {
		return null
	}

	return when (uri.authority) {
		STARTED -> WidgetLink.Started(id)
		CHANNEL -> WidgetLink.Channel(id)
		else -> null
	}
}

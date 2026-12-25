package com.yonn2222.zapp.data.live.channels

import android.content.Context
import com.yonn2222.zapp.util.IntentHelper
import java.io.Serializable

data class ChannelModel(
	val id: String,
	val name: String,
	val subtitle: String?,
	var streamUrl: String,
	val drawableId: Int,
	val color: Int
) : Serializable {

	fun playExternally(context: Context) {
		IntentHelper.playVideo(context, streamUrl, name)
	}
}

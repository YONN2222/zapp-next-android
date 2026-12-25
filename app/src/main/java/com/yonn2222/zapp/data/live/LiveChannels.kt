package com.yonn2222.zapp.data.live

import com.yonn2222.zapp.data.live.channels.ChannelModel
import com.yonn2222.zapp.data.settings.LiveFilter

/** Regional variants which show the same programme most of the day. */
private val regionGroups = listOf(
	setOf("br_nord", "br_sued"),
	setOf("mdr_sachsen", "mdr_sachsen_anhalt", "mdr_thueringen"),
	setOf("ndr_hh", "ndr_mv", "ndr_nds", "ndr_sh"),
	setOf("rbb_berlin", "rbb_brandenburg"),
	setOf("swr_bw", "swr_rp")
)
private val regionalChannels = regionGroups.flatten() + setOf("hr", "rb", "sr", "wdr")
private val kidsChannels = setOf("kika")

/** @param channelIds contains one chosen variant per broadcaster, for all others the first one counts */
data class ChosenRegions(val channelIds: Set<String>) {

	fun choose(channelId: String): ChosenRegions {
		return ChosenRegions(channelIds - regionGroup(channelId) + channelId)
	}
}

/** @return all variants of the broadcaster of this channel, only itself if it has no variants */
fun regionalVariants(channel: ChannelModel, channels: List<ChannelModel>): List<ChannelModel> {
	val group = regionGroup(channel.id)
	return channels.filter { it.id in group }
}

/** @param channels visible channels in the order of the user */
fun filterChannels(
	channels: List<ChannelModel>,
	filter: LiveFilter,
	favoriteIds: Set<String>,
	regions: ChosenRegions
): List<ChannelModel> = when (filter) {
	LiveFilter.All -> channels.filter { channel ->
		val variants = regionalVariants(channel, channels)
		channel == (variants.find { it.id in regions.channelIds } ?: variants.first())
	}

	LiveFilter.Favorites -> channels.filter { it.id in favoriteIds }
	LiveFilter.Regional -> channels.filter { it.id in regionalChannels }
	LiveFilter.Kids -> channels.filter { it.id in kidsChannels }
}

private fun regionGroup(channelId: String): Set<String> {
	return regionGroups.find { channelId in it } ?: setOf(channelId)
}

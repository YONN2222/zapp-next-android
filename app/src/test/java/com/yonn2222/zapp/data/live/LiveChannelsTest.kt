package com.yonn2222.zapp.data.live

import com.yonn2222.zapp.data.live.channels.ChannelModel
import com.yonn2222.zapp.data.settings.LiveFilter
import org.junit.Assert.assertEquals
import org.junit.Test

class LiveChannelsTest {

	private val channels = listOf("ndr_sh", "das_erste", "ndr_hh", "kika", "hr").map { id ->
		ChannelModel(id, name = id, subtitle = null, streamUrl = "", drawableId = 0, color = 0)
	}

	@Test
	fun regionalVariantsAreOneCardAtTheFirstPlace() {
		assertEquals(listOf("ndr_sh", "das_erste", "kika", "hr"), filter(LiveFilter.All))
	}

	@Test
	fun chosenRegionReplacesTheFirstOne() {
		val regions = ChosenRegions(setOf("ndr_sh", "br_nord")).choose("ndr_hh")

		assertEquals(setOf("ndr_hh", "br_nord"), regions.channelIds)
		assertEquals(listOf("das_erste", "ndr_hh", "kika", "hr"), filter(LiveFilter.All, regions))
	}

	@Test
	fun hiddenRegionDoesNotHideTheBroadcaster() {
		assertEquals(listOf("ndr_sh", "das_erste", "kika", "hr"), filter(LiveFilter.All, ChosenRegions(setOf("ndr_mv"))))
	}

	@Test
	fun otherFiltersShowEveryVariant() {
		assertEquals(listOf("ndr_sh", "ndr_hh", "hr"), filter(LiveFilter.Regional))
		assertEquals(listOf("kika"), filter(LiveFilter.Kids))
		assertEquals(listOf("ndr_hh", "hr"), filter(LiveFilter.Favorites))
	}

	private fun filter(filter: LiveFilter, regions: ChosenRegions = ChosenRegions(emptySet())): List<String> {
		return filterChannels(channels, filter, favoriteIds = setOf("hr", "ndr_hh"), regions).map { it.id }
	}
}

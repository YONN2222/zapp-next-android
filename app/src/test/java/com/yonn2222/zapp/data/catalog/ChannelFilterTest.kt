package com.yonn2222.zapp.data.catalog

import com.google.gson.Gson
import com.google.gson.JsonArray
import com.yonn2222.zapp.data.settings.EntryOrder
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ChannelFilterTest {

	private val zdfOff = EntryOrder(hiddenKeys = setOf("zdf"))

	/** Spellings the sources really delivered on 24 December 2026. */
	@Test
	fun namesOfAllSourcesAreKnown() {
		val channels = mapOf(
			"WDR Düsseldorf" to "wdr", "SWR RLP" to "swr", "MDR THÜRINGEN" to "mdr", "BR Fernsehen Süd" to "br",
			"ARD alpha" to "ard_alpha", "ARD-alpha" to "ard_alpha", "ARD" to "das_erste", "rbtv" to "rb",
			"Funk.net" to "funk", "3Sat" to "dreisat", "ZDF-tivi" to "zdf", "ARTE.DE" to "arte", " KiKA " to "kika"
		)

		assertEquals(channels, channels.mapValues { (name) -> testChannelTable.findByName(name)?.channel })
	}

	@Test
	fun aBroadcasterOnlyMakesTheVideosOfItsOwnChannels() {
		assertTrue(everyChannel.isOwnChannel(Broadcaster.Ard, "Das Erste"))
		assertTrue(everyChannel.isOwnChannel(Broadcaster.Zdf, "3sat"))
		assertFalse(everyChannel.isOwnChannel(Broadcaster.Zdf, "Das Erste"))
		assertTrue(everyChannel.isOwnChannel(Broadcaster.Zdf, "Unknown"))
	}

	@Test
	fun everyNameAndKeyOfTheTableIsUnique() {
		val channels = testChannelTable.mediatheken.flatMap { it.channels }
		val names = channels.flatMap { it.names }

		assertEquals(names.distinct(), names)
		assertEquals(names.map { it.lowercase() }, names)
		assertEquals(channels.map { it.key }.distinct(), channels.map { it.key })
	}

	@Test
	fun everyLiveChannelAndEveryBroadcasterIsInTheTable() {
		val liveChannels = Gson().fromJson(File("src/main/res/raw/channels.json").reader(), JsonArray::class.java)

		liveChannels.map { it.asJsonObject["id"].asString }.forEach { id ->
			assertNotNull(id, testChannelTable.findByLiveId(id))
		}
		assertEquals(Broadcaster.entries, everyChannel.broadcasters)
	}

	@Test
	fun switchedOffChannelIsGoneAtEveryBroadcaster() {
		val filter = ChannelFilter(testChannelTable, channelsOff = setOf("dreisat"))

		assertFalse(filter.shows(item(Broadcaster.Zdf, "3Sat")))
		assertFalse(filter.shows(item(Broadcaster.Ard, "3Sat")))
		assertFalse(filter.showsLiveChannel("dreisat"))
		assertTrue(filter.shows(item(Broadcaster.Zdf, "ZDF")))
		assertTrue(Broadcaster.Zdf in filter.broadcasters)
	}

	@Test
	fun switchedOffMediathekTakesItsChannelsWithIt() {
		val filter = ChannelFilter(testChannelTable, zdfOff)

		assertEquals(Broadcaster.entries - Broadcaster.Zdf, filter.broadcasters)
		assertFalse(filter.shows(item(Broadcaster.Ard, "ZDFneo")))
		assertFalse(filter.shows(item(Broadcaster.Zdf, "Neuer Sender")))
		assertFalse(filter.showsLiveChannel("kika"))
		assertTrue(filter.shows(item(Broadcaster.Ard, "ARD")))
	}

	@Test
	fun unknownAndMissingNamesStayVisible() {
		val filter = ChannelFilter(testChannelTable, zdfOff, channelsOff = setOf("wdr"))

		assertTrue(filter.shows(item(Broadcaster.Ard, "Sportschau")))
		assertTrue(filter.shows(item(Broadcaster.Ard, null)))
	}

	@Test
	fun theLastMediathekCanNotBeSwitchedOff() {
		val onlyArd = ChannelFilter(testChannelTable, only(Broadcaster.Ard))

		assertFalse(onlyArd.canSwitchOffMediathek("ard"))
		// the app can not ask it, so it does not count
		assertTrue(onlyArd.canSwitchOffMediathek("bundestag"))
		assertTrue(ChannelFilter(testChannelTable, zdfOff).canSwitchOffMediathek("ard"))
	}

	@Test
	fun theLastChannelCanNotBeSwitchedOff() {
		val onlyZdf = only(Broadcaster.Zdf)
		val onlyKika = ChannelFilter(testChannelTable, onlyZdf, setOf("zdf", "zdf_neo", "zdf_info", "dreisat"))

		assertFalse(onlyKika.canSwitchOffChannel("kika"))
		assertTrue(ChannelFilter(testChannelTable, onlyZdf, setOf("zdf", "zdf_neo", "zdf_info")).canSwitchOffChannel("kika"))
		// nothing would be left of the ZDF, which is the only other one
		assertFalse(
			ChannelFilter(
				testChannelTable,
				only(Broadcaster.Zdf, Broadcaster.Arte),
				setOf("zdf", "zdf_neo", "zdf_info", "dreisat", "kika")
			).canSwitchOffMediathek("arte")
		)
	}

	private fun only(vararg broadcasters: Broadcaster): EntryOrder {
		return EntryOrder(hiddenKeys = (Broadcaster.entries - broadcasters.toSet()).map { it.key }.toSet())
	}

	private fun item(source: Broadcaster, channel: String?) =
		CatalogItem("id", source, CatalogItemKind.Video, "Film", channel = channel)
}

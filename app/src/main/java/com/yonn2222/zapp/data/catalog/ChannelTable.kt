package com.yonn2222.zapp.data.catalog

import androidx.annotation.Keep
import com.google.gson.Gson
import java.io.Reader

/** Has nothing to do with the list of the live channels in `channels.json`. */
const val CHANNEL_TABLE_FILE = "source-channels.json"

/** @param key the one of its [Broadcaster], if the app can ask it */
@Keep
data class Mediathek(val key: String, val name: String, val channels: List<SourceChannel>)

/**
 * @param names everything the sources call it, in lower case
 * @param live ids of its live channels
 */
@Keep
data class SourceChannel(val key: String, val name: String, val names: List<String>, val live: List<String>)

/** Keys of a channel and of the Mediathek it belongs to. */
data class ChannelPlace(val mediathek: String, val channel: String)

/** The sources use many names for the same channel, this table says which belong together. */
class ChannelTable(json: Reader) {

	@Keep
	private class Table(val mediatheken: List<Mediathek>)

	/** In their default order. */
	val mediatheken: List<Mediathek> = json.use { Gson().fromJson(it, Table::class.java) }.mediatheken

	private val placesByName = placesBy { it.names }
	private val placesByLiveId = placesBy { it.live }

	/** @return null for a name that is not in the table */
	fun findByName(name: String): ChannelPlace? = placesByName[name.trim().lowercase()]

	/** @return our name of the channel, the given one if it is not in the table */
	fun nameOf(name: String): String {
		val place = findByName(name) ?: return name
		val channels = mediatheken.find { it.key == place.mediathek }?.channels.orEmpty()

		return channels.find { it.key == place.channel }?.name ?: name
	}

	fun findByLiveId(id: String): ChannelPlace? = placesByLiveId[id]

	private fun placesBy(values: (SourceChannel) -> List<String>): Map<String, ChannelPlace> {
		return mediatheken.flatMap { mediathek ->
			mediathek.channels.flatMap { channel ->
				values(channel).map { it to ChannelPlace(mediathek.key, channel.key) }
			}
		}.toMap()
	}
}

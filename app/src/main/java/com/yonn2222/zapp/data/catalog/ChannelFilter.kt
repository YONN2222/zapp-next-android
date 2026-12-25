package com.yonn2222.zapp.data.catalog

import com.yonn2222.zapp.data.settings.EntryOrder

private const val KIDS_CHANNEL = "kika"
private const val FORBIDDEN_AGE = 12

/**
 * What stays when the user has switched off Mediatheken or single channels, and in a kids profile. Not
 * for things the user chose: the list, started shows and downloads stay and can be played.
 *
 * @param mediatheken order and switched off ones, by their keys in the [table]
 * @param channelsOff keys of channels in the [table]
 * @param isForKids only shows what is surely for children, everything unclear stays out
 */
class ChannelFilter(
	private val table: ChannelTable,
	private val mediatheken: EntryOrder = EntryOrder(),
	private val channelsOff: Set<String> = emptySet(),
	val isForKids: Boolean = false
) {

	private val mediathekenOn = mediatheken.visibleKeys(table.mediatheken.map { it.key })

	/** All that are asked, in the order of the user. */
	val broadcasters: List<Broadcaster> = mediathekenOn.mapNotNull { key ->
		Broadcaster.entries.find { it.key == key }
	}

	/** @return false for "Das Erste" in the Mediathek of ZDF, true for channels nobody knows */
	fun isOwnChannel(broadcaster: Broadcaster, channel: String?): Boolean {
		val place = table.findByName(channel.orEmpty()) ?: return true
		return place.mediathek == broadcaster.key
	}

	fun shows(item: CatalogItem): Boolean {
		val channel = table.findByName(item.channel.orEmpty())
		val isAllowed = !isForKids || item.isForKids == true || channel?.channel == KIDS_CHANNEL

		return item.source in broadcasters && isOn(channel) && isAllowed && isYoungEnough(item.minimumAge)
	}

	/** Episodes do not say that they are for children, but some have a rating of their own. */
	fun isYoungEnough(minimumAge: Int?): Boolean = !isForKids || (minimumAge ?: 0) < FORBIDDEN_AGE

	/** For shows that only name their channel. A name that is not in the table stays visible. */
	fun showsChannel(name: String): Boolean = isOnForViewer(table.findByName(name))

	fun showsLiveChannel(id: String): Boolean = isOnForViewer(table.findByLiveId(id))

	fun visibleRows(rows: List<CatalogRow>): List<CatalogRow> {
		return rows
			.map { row -> row.copy(items = visibleItems(row.items, row)) }
			.filter { it.items.isNotEmpty() }
	}

	/**
	 * Everything in a row for children counts as being for them, also later on its own page.
	 *
	 * @param items of this row, also of its next pages
	 */
	fun visibleItems(items: List<CatalogItem>, row: CatalogRow): List<CatalogItem> {
		val isKidsRow = isForKids && row.group == KIDS_GROUP
		return items.map { if (isKidsRow) it.copy(isForKids = true) else it }.filter(::shows)
	}

	fun canSwitchOffMediathek(key: String): Boolean {
		val hiddenKeys = mediatheken.hiddenKeys + key
		return ChannelFilter(table, mediatheken.copy(hiddenKeys = hiddenKeys), channelsOff).leavesAnything
	}

	fun canSwitchOffChannel(key: String): Boolean {
		return ChannelFilter(table, mediatheken, channelsOff + key).leavesAnything
	}

	/** Mediatheken the app can not ask do not count, the catalog would be empty with them alone. */
	private val leavesAnything: Boolean
		get() = table.mediatheken.any { mediathek ->
			broadcasters.any { it.key == mediathek.key } && mediathek.channels.any { it.key !in channelsOff }
		}

	/** For links and shortcuts, which can also lead to a channel that is hidden. */
	fun mayOpenLiveChannel(id: String): Boolean = !isForKids || table.findByLiveId(id)?.channel == KIDS_CHANNEL

	private fun isOnForViewer(place: ChannelPlace?): Boolean {
		return isOn(place) && (!isForKids || place?.channel == KIDS_CHANNEL)
	}

	private fun isOn(place: ChannelPlace?): Boolean {
		return place == null || (place.mediathek in mediathekenOn && place.channel !in channelsOff)
	}
}

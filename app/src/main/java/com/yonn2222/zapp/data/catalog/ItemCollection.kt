package com.yonn2222.zapp.data.catalog

import kotlin.math.abs

private const val MAX_DURATION_DIFFERENCE = 60

/** Collects items in their order and finds out when two of them are the same show. */
class ItemCollection {

	private val _items = mutableListOf<CatalogItem>()
	val items: List<CatalogItem>
		get() = _items

	private val positionsByTitle = HashMap<String, MutableList<Int>>()

	fun copy() = ItemCollection().also { copy ->
		copy._items += _items
		positionsByTitle.forEach { (title, positions) -> copy.positionsByTitle[title] = positions.toMutableList() }
	}

	/**
	 * The broadcaster that made a show replaces a copy of another one, at the same place.
	 *
	 * @return false if the show was already there
	 */
	fun add(item: CatalogItem): Boolean {
		val positions = positionsByTitle.getOrPut(comparableTitle(item.title)) { mutableListOf() }
		val existing = positions.find { isSameShow(_items[it], item) }

		if (existing == null) {
			positions.add(_items.size)
			_items.add(item)
			return true
		}

		if (isCopy(_items[existing]) && !isCopy(item)) {
			_items[existing] = item
		}
		return false
	}
}

/** @return every show once */
fun withoutCopies(items: List<CatalogItem>): List<CatalogItem> {
	return ItemCollection().apply { items.forEach { add(it) } }.items
}

/** Different films can have the same title too. */
fun isSameShow(first: CatalogItem, second: CatalogItem): Boolean {
	return when {
		comparableTitle(first.title) != comparableTitle(second.title) -> false
		first.libraryId == second.libraryId -> true
		first.kind != second.kind -> false
		first.kind == CatalogItemKind.Series -> true
		// the same broadcaster uses one title for many videos, for example for news
		first.source == second.source -> false
		else -> haveSameLength(first, second)
	}
}

/** Broadcasters cut the same video a little differently. */
fun haveSameLength(first: CatalogItem, second: CatalogItem): Boolean {
	val seconds = first.durationSeconds ?: return false
	val otherSeconds = second.durationSeconds ?: return false

	return abs(seconds - otherSeconds) <= MAX_DURATION_DIFFERENCE
}

/** @return true if the channel belongs to another broadcaster than the one that delivers it */
private fun isCopy(item: CatalogItem): Boolean {
	val channel = item.channel ?: return false

	return Broadcaster.entries.any { it != item.source && channel.startsWith(it.name, ignoreCase = true) }
}

package com.yonn2222.zapp.data.catalog

import java.util.concurrent.ConcurrentHashMap
import kotlin.time.Duration.Companion.minutes

/** Also after a restart. The servers refuse an address that starts the app too often. */
private val START_PAGE_LIFETIME = 30.minutes

/** The pages an app start shows first. Children have one of their own. */
private val START_PAGES = setOf(CatalogPage.Home, CatalogPage.Kids)

/** The last rows of every broadcaster, those of the start pages also after a restart. */
class RowsCache(private val file: HomeRowsFile, private val currentMillis: () -> Long) {

	private val rows = ConcurrentHashMap<Pair<Broadcaster, CatalogPage>, Cached<StoredRows>>()

	/** @return the last known rows, no matter how old they are */
	fun get(broadcaster: Broadcaster, page: CatalogPage): List<CatalogRow> = rows[broadcaster to page]?.value?.rows.orEmpty()

	fun getAll(): List<CatalogRow> = rows.values.flatMap { it.value.rows }

	/** @return null if the broadcaster has to be asked */
	fun getFresh(broadcaster: Broadcaster, page: CatalogPage, groups: Set<String>?): List<CatalogRow>? {
		val cached = rows[broadcaster to page] ?: return null
		val lifetime = if (page in START_PAGES) START_PAGE_LIFETIME else CACHE_LIFETIME

		return cached.value.takeIf { cached.isFresh(currentMillis(), lifetime) && it.has(groups) }?.rows
	}

	suspend fun put(broadcaster: Broadcaster, page: CatalogPage, newRows: List<CatalogRow>, groups: Set<String>?) {
		val stored = StoredRows(newRows, currentMillis(), groups)
		rows[broadcaster to page] = Cached(stored, stored.loadedAt)

		if (page in START_PAGES) {
			file.write(broadcaster, page, stored)
		}
	}

	suspend fun readFromDisk(broadcasters: List<Broadcaster>, page: CatalogPage) {
		if (page !in START_PAGES) {
			return
		}

		broadcasters.filter { rows[it to page] == null }.forEach { broadcaster ->
			file.read(broadcaster, page)?.let { stored ->
				// another page load can have put fresh rows there in the meantime
				rows.putIfAbsent(broadcaster to page, Cached(stored, stored.loadedAt))
			}
		}
	}
}

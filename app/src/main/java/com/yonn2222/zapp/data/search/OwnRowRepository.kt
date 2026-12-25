package com.yonn2222.zapp.data.search

import androidx.annotation.Keep
import com.google.gson.reflect.TypeToken
import com.yonn2222.zapp.data.JsonFile
import com.yonn2222.zapp.data.catalog.CatalogItem
import com.yonn2222.zapp.data.catalog.ChannelFilter
import com.yonn2222.zapp.data.settings.Setting
import java.io.File
import java.util.UUID
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.minutes
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.last
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

const val MAX_OWN_ROWS = 10
private const val MAX_ITEMS = 24

/** A filter can leave little of a page, but a row must not load for ever. */
private const val MAX_PAGES = 3
private val LIFETIME = 30.minutes
private val KEPT_FOR = 7.days

/** @param loadedAt time of the clock on the wall, so it is still true after a restart */
@Keep
private data class StoredItems(val items: List<CatalogItem>, val loadedAt: Long)

/** Rows of home the user has made of searches. */
class OwnRowRepository(
	private val setting: Setting<List<OwnRow>>,
	private val catalogSearch: CatalogSearch,
	private val channelFilter: () -> ChannelFilter,
	/** Keeps the last items of all rows, so home has them at once. */
	cacheFile: File,
	private val currentMillis: () -> Long = System::currentTimeMillis
) {

	val rows: StateFlow<List<OwnRow>> = setting.value

	private val itemsFile = JsonFile<Map<String, StoredItems>>(
		cacheFile,
		object : TypeToken<Map<String, StoredItems>>() {}.type
	)

	// a file can not be written from several threads
	private val fileMutex = Mutex()

	val isFull: Boolean
		get() = rows.value.size >= MAX_OWN_ROWS

	/** @return false if there are already as many rows as possible */
	fun save(title: String, search: SearchRequest): Boolean = add(OwnRow(newKey(), title.trim(), search))

	fun rowOfCollection(collectionId: String): OwnRow? = rows.value.find { it.collectionId == collectionId }

	/** Shows a collection on home or takes it off again. */
	fun toggleCollection(collectionId: String, name: String) {
		val row = rowOfCollection(collectionId)

		if (row == null) {
			add(OwnRow(newKey(), name, search = null, collectionId))
		} else {
			delete(row.key)
		}
	}

	private fun newKey() = "$OWN_ROW_PREFIX${UUID.randomUUID()}"

	private fun add(row: OwnRow): Boolean {
		if (isFull) {
			return false
		}

		setting.set(rows.value + row)
		return true
	}

	fun rename(key: String, title: String) {
		setting.set(rows.value.map { if (it.key == key) it.copy(title = title.trim()) else it })
	}

	fun delete(key: String) {
		setting.set(rows.value.filter { it.key != key })
	}

	/**
	 * Emits the last known items at once and then the current ones, which can also be none.
	 *
	 * @param isRefresh asks the broadcasters even if the known items are still fresh
	 * @throws Exception if no broadcaster can be reached
	 */
	fun loadItems(row: OwnRow, isRefresh: Boolean = false): Flow<List<CatalogItem>> = flow {
		// the shows of a collection are already there
		val search = row.search ?: return@flow
		val stored = readItems()[row.key]
		val knownItems = stored?.items.orEmpty()
		if (knownItems.isNotEmpty()) {
			emit(knownItems)
		}

		if (isRefresh || stored == null || !isFresh(stored)) {
			// nothing found can also mean that a broadcaster has failed
			val items = searchItems(search).ifEmpty { knownItems }
			writeItems(row.key, items)
			emit(items)
		}
	}
		// a channel can have been switched off since the items were saved
		.map { items -> items.filter(channelFilter()::shows) }
		.distinctUntilChanged()

	private fun isFresh(stored: StoredItems): Boolean {
		return currentMillis() - stored.loadedAt in 0 until LIFETIME.inWholeMilliseconds
	}

	private suspend fun searchItems(search: SearchRequest): List<CatalogItem> {
		var results = catalogSearch.load(search).last()
		var pageCount = 1

		while (results.results.size < MAX_ITEMS && results.nextPages.isNotEmpty() && pageCount < MAX_PAGES) {
			results = catalogSearch.load(search, results).last()
			pageCount++
		}

		return results.results.take(MAX_ITEMS).map { it.item }
	}

	private suspend fun readItems(): Map<String, StoredItems> = withContext(Dispatchers.IO) {
		fileMutex.withLock { itemsFile.read().orEmpty() }
	}

	private suspend fun writeItems(key: String, items: List<CatalogItem>) = withContext(Dispatchers.IO) {
		fileMutex.withLock {
			// all profiles share the file, so nobody here knows which rows were deleted
			val oldest = currentMillis() - KEPT_FOR.inWholeMilliseconds
			val stored = itemsFile.read().orEmpty().filterValues { it.loadedAt >= oldest }
			itemsFile.write(stored + (key to StoredItems(items, currentMillis())))
		}
	}
}

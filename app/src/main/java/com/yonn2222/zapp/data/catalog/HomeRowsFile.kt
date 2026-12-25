package com.yonn2222.zapp.data.catalog

import androidx.annotation.Keep
import com.yonn2222.zapp.BuildConfig
import com.yonn2222.zapp.data.JsonFile
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

private const val NAME_PREFIX = "home_"

/** The version is part of the name because the format can change with every release. */
private const val NAME_SUFFIX = "_${BuildConfig.VERSION_CODE}.json"

/**
 * @param loadedAt time of the clock on the wall, so it is still true after a restart
 * @param groups the rows that were asked for, null for all
 */
@Keep
data class StoredRows(val rows: List<CatalogRow>, val loadedAt: Long, val groups: Set<String>? = null) {

	fun has(wanted: Set<String>?): Boolean = groups == null || wanted != null && groups.containsAll(wanted)
}

/** Keeps the last rows of the start pages of every broadcaster on disk, so there is content at once. */
class HomeRowsFile(private val directory: File) {

	// a file can not be written from several threads
	private val mutex = Mutex()

	/** @return null if there is no readable file */
	suspend fun read(broadcaster: Broadcaster, page: CatalogPage): StoredRows? = withFileAccess {
		file(broadcaster, page).read()
	}

	suspend fun write(broadcaster: Broadcaster, page: CatalogPage, rows: StoredRows) = withFileAccess {
		deleteFilesOfOtherVersions()
		file(broadcaster, page).write(rows)
	}

	private fun deleteFilesOfOtherVersions() {
		directory.listFiles().orEmpty()
			.filter { it.name.startsWith(NAME_PREFIX) && NAME_SUFFIX !in it.name }
			.forEach { it.delete() }
	}

	private fun file(broadcaster: Broadcaster, page: CatalogPage): JsonFile<StoredRows> {
		val pageName = if (page == CatalogPage.Kids) "kids_" else ""
		return JsonFile(File(directory, NAME_PREFIX + pageName + broadcaster.key + NAME_SUFFIX), StoredRows::class.java)
	}

	private suspend fun <T> withFileAccess(action: () -> T): T = withContext(Dispatchers.IO) {
		mutex.withLock { action() }
	}
}

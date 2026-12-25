package com.yonn2222.zapp.data.backup

import androidx.annotation.Keep
import com.google.gson.JsonObject
import com.yonn2222.zapp.data.catalog.CatalogItem
import com.yonn2222.zapp.data.collections.CollectionOrder
import com.yonn2222.zapp.data.history.HistoryEntry
import com.yonn2222.zapp.data.library.KeptTitle
import com.yonn2222.zapp.data.library.MediathekShow
import com.yonn2222.zapp.data.library.toCatalogItem
import com.yonn2222.zapp.data.search.SearchOrder
import org.joda.time.DateTime

const val BACKUP_FORMAT = "zapp-backup"

/** Goes up as soon as an app with the old number could not read the file any more. */
const val BACKUP_VERSION = 1

// The iOS app reads and writes the same file, so no name here may change.

/** @param device settings, see [BackupSettings] */
@Keep
data class BackupFile(
	val createdAt: DateTime,
	val device: JsonObject,
	val profiles: List<BackupProfile>,
	val format: String = BACKUP_FORMAT,
	val version: Int = BACKUP_VERSION
)

@Keep
data class BackupProfile(
	val name: String,
	val picture: String,
	val isKids: Boolean,
	val settings: JsonObject,
	val ownRows: List<BackupRow>,

	/** Last added first. */
	val saved: List<BackupTitle>,

	/** Last played first. */
	val progress: List<BackupProgress>,

	/** Last one first. */
	val history: List<HistoryEntry>,

	/** Last one first. Missing in older files and if there are none. */
	val followed: List<CatalogItem>?,

	/** The oldest one first. Missing in older files and if there are none. */
	val collections: List<BackupCollection>?
) {
	/** Nobody knows for which age the videos of the classic search are. */
	fun withoutClassicSearch() = copy(
		ownRows = ownRows.filter { it.search == null || it.search.tab != null },
		saved = saved.filter { it.item != null },
		progress = progress.filter { it.show.toCatalogItem() != null },
		history = history.filter { it.show.toCatalogItem() != null },
		collections = collections?.map { collection -> collection.copy(shows = collection.shows.filter { it.item != null }) }
	)
}

/** Has either an [item] or a [show]. */
@Keep
data class BackupTitle(val item: CatalogItem?, val show: MediathekShow?, val savedAt: DateTime) {

	val title: KeptTitle
		get() = KeptTitle(item?.libraryId ?: show!!.apiId, item, show.takeIf { item == null })
}

/** Position and duration are in seconds. */
@Keep
data class BackupProgress(val show: MediathekShow, val position: Double, val duration: Double, val playedAt: DateTime)

/** @param shows in the order sorted by hand */
@Keep
data class BackupCollection(
	val id: String,
	val name: String,
	val createdAt: DateTime,

	/** Null if a newer app knows more orders. */
	val sortOrder: CollectionOrder?,
	val shows: List<BackupTitle>
)

/** Row of home: a search or a collection. */
@Keep
data class BackupRow(val id: String, val name: String, val search: BackupSearch?, val collectionId: String?)

/** @param tab of the search, null for a search of the classic mode */
@Keep
data class BackupSearch(val query: String, val limits: BackupLimits, val order: SearchOrder?, val tab: String?)

/** @param onlyWithSubtitles only known to this app, null for no */
@Keep
data class BackupLimits(
	val sources: List<String>,

	// 0 means no limit
	val minMinutes: Int,
	val maxMinutes: Int,
	val onlyWithSubtitles: Boolean? = null
)

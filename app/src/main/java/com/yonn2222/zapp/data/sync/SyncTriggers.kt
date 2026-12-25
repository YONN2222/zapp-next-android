package com.yonn2222.zapp.data.sync

import androidx.room.RoomDatabase
import androidx.sqlite.db.SupportSQLiteDatabase

private const val NOW = "CAST((julianday('now') - 2440587.5) * 86400000 AS INTEGER)"
private const val HAS_COLLECTION =
	"EXISTS (SELECT 1 FROM ShowCollection WHERE profileId = OLD.profileId AND id = OLD.collectionId)"

/**
 * The database itself notes the time of every change, so no code that changes a list can forget it.
 * Changing one of these triggers needs a migration that drops the old one.
 */
object SyncTriggers : RoomDatabase.Callback() {

	override fun onOpen(db: SupportSQLiteDatabase) = createSyncTriggers(db)
}

fun createSyncTriggers(db: SupportSQLiteDatabase) {
	noteAddedAndDeleted(db, "SavedTitle", SAVED) { row -> "$row.libraryId" }

	noteAddedAndDeleted(db, "History", HISTORY) { row -> "$row.id" }
	noteChange(db, HISTORY, "UPDATE ON History", "NEW.profileId", "NEW.id")

	noteAddedAndDeleted(db, "ShowCollection", COLLECTIONS) { row -> "$row.id" }
	noteChange(db, COLLECTIONS, "UPDATE ON ShowCollection", "NEW.profileId", "NEW.id")

	val idInCollection = { row: String -> "$row.collectionId || '/' || $row.libraryId" }
	noteChange(db, COLLECTION_SHOWS, "INSERT ON CollectionShow", "NEW.profileId", idInCollection("NEW"))
	noteChange(
		db, COLLECTION_SHOWS, "DELETE ON CollectionShow", "OLD.profileId", idInCollection("OLD"),
		isDeleted = "1", condition = HAS_COLLECTION
	)
	forgetShowsOfDeletedCollections(db, idInCollection("OLD"))
	noteChange(
		db, COLLECTION_SHOWS, "UPDATE ON CollectionShow", "NEW.profileId", idInCollection("NEW"),
		condition = "OLD.position != NEW.position"
	)

	// a row without a position only belongs to a download or has been reset
	noteChange(
		db, PROGRESS, "UPDATE ON ProfileShow", "NEW.profileId",
		"(SELECT apiId FROM PersistedMediathekShow WHERE id = NEW.showId)",
		isDeleted = "NEW.playbackPosition = 0",
		condition = "OLD.playbackPosition != NEW.playbackPosition"
	)
}

/**
 * Whoever deletes a collection does not delete its shows. They stay in the synced file, so they are
 * back if another device brings the collection back.
 */
private fun forgetShowsOfDeletedCollections(db: SupportSQLiteDatabase, entryId: String) = db.execSQL(
	"CREATE TRIGGER IF NOT EXISTS sync_DELETE_ON_CollectionShow_with_collection " +
		"AFTER DELETE ON CollectionShow WHEN NOT $HAS_COLLECTION BEGIN " +
		"DELETE FROM SyncChange WHERE profileId = OLD.profileId AND list = '$COLLECTION_SHOWS' AND entryId = $entryId; END"
)

private fun noteAddedAndDeleted(db: SupportSQLiteDatabase, table: String, list: String, entryId: (row: String) -> String) {
	noteChange(db, list, "INSERT ON $table", "NEW.profileId", entryId("NEW"))
	noteChange(db, list, "DELETE ON $table", "OLD.profileId", entryId("OLD"), isDeleted = "1")
}

/** All of these parameters are SQL, except [list], which is a name in the synced file. */
private fun noteChange(
	db: SupportSQLiteDatabase,
	list: String,
	event: String,
	profileId: String,
	entryId: String,
	isDeleted: String = "0",
	condition: String = "1"
) {
	val name = "sync_${event.replace(' ', '_')}"
	val sameEntry = "profileId = $profileId AND list = '$list' AND entryId = $entryId"

	// not "INSERT OR REPLACE", because the statement that changes the list decides what happens on a conflict
	db.execSQL(
		"CREATE TRIGGER IF NOT EXISTS $name AFTER $event WHEN $condition BEGIN " +
			"INSERT INTO SyncChange (profileId, list, entryId, changedAt, changedBy, isDeleted) " +
			"SELECT $profileId, '$list', $entryId, 0, NULL, 0 " +
			"WHERE NOT EXISTS (SELECT 1 FROM SyncChange WHERE $sameEntry); " +
			"UPDATE SyncChange SET changedAt = MAX($NOW, changedAt + 1), changedBy = NULL, isDeleted = $isDeleted " +
			"WHERE $sameEntry; END"
	)
}

package com.yonn2222.zapp.data.backup

import com.google.gson.Gson
import com.google.gson.JsonArray
import com.google.gson.JsonElement
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import com.google.gson.JsonSerializer
import com.yonn2222.zapp.data.catalog.CatalogItem
import com.yonn2222.zapp.data.collections.CollectionOrder
import com.yonn2222.zapp.data.history.HistoryEntry
import com.yonn2222.zapp.data.library.MediathekShow
import com.yonn2222.zapp.data.sharedGson
import java.io.Reader
import java.util.UUID
import org.joda.time.DateTime

/** The year 2100. */
const val LATEST_MILLIS = 4_102_444_800_000L

/** Longer than any video. */
private const val LONGEST_SECONDS = 7 * 24 * 3600.0

private val showKeys = listOf("id", "topic", "title", "channel", "url_video", "timestamp", "size", "filmlisteTimestamp")
private val itemKeys = listOf("id", "source", "kind", "title")
private val historyKeys = listOf("id", "showId", "title", "channel", "start", "end", "playedSeconds", "length", "share")

class BrokenBackupException(cause: Throwable? = null) : Exception("This is not a backup or it is damaged.", cause)

class NewerBackupException : Exception("The backup comes from a newer app.")

/** The iOS app stores the length of a show as a number and ids in capitals. */
private val backupGson: Gson = sharedGson.newBuilder()
	.registerTypeAdapter(
		MediathekShow::class.java,
		JsonSerializer<MediathekShow> { show, _, _ ->
			sharedGson.toJsonTree(show).asJsonObject.apply {
				remove("duration")
				show.duration?.toIntOrNull()?.let { addProperty("duration", it) }
			}
		}
	)
	.setPrettyPrinting()
	.create()

/** A long history does not fit into one text on every device. */
fun BackupFile.writeTo(output: Appendable) = backupGson.toJson(this, output)

/** One entry of a list in the backup, the synced file has the same ones. */
fun toBackupJson(entry: Any): JsonObject = backupGson.toJsonTree(entry).asJsonObject

fun capitalId(id: String): String = id.uppercase()

/**
 * Reads everything before anything is changed. Entries with impossible numbers or from a broadcaster this
 * version does not know are left out.
 *
 * @throws BrokenBackupException
 * @throws NewerBackupException
 */
fun readBackup(input: Reader): BackupFile {
	// a damaged file can break at any place and with any of the exceptions of the parser
	val file = try {
		JsonParser.parseReader(input).asJsonObject.also { check(it["format"].asString == BACKUP_FORMAT) }
	} catch (e: RuntimeException) {
		throw BrokenBackupException(e)
	}

	return try {
		if (file["version"].asInt > BACKUP_VERSION) throw NewerBackupException()
		val profiles = file.array("profiles").map { readProfile(it.asJsonObject) }
		check(profiles.isNotEmpty())
		BackupFile(sharedGson.fromJson(file.required("createdAt"), DateTime::class.java), file.required("device").asJsonObject, profiles)
	} catch (e: RuntimeException) {
		throw BrokenBackupException(e)
	}
}

private fun readProfile(profile: JsonObject) = BackupProfile(
	name = profile.required("name").asString,
	picture = profile.required("picture").asString,
	isKids = profile.required("isKids").asBoolean,
	settings = profile.required("settings").asJsonObject,
	ownRows = profile.array("ownRows").mapNotNull(::readRow),
	saved = profile.array("saved").mapNotNull(::readTitle),
	progress = profile.array("progress").mapNotNull(::readProgress),
	history = profile.array("history").mapNotNull(::readHistoryEntry),
	followed = profile.optionalArray("followed")?.mapNotNull(::readItem),
	collections = profile.optionalArray("collections")?.map(::readCollection)
).let { if (it.isKids) it.withoutClassicSearch() else it }

fun readRow(json: JsonElement): BackupRow? {
	val row = json.asJsonObject
	row.requireAll(listOf("id", "name"))
	row["search"]?.asJsonObject?.let { search ->
		search.requireAll(listOf("query", "limits", "order"))
		search["limits"].asJsonObject.requireAll(listOf("sources", "minMinutes", "maxMinutes"))
	}

	if (!hasPossibleNumbers(row)) {
		return null
	}
	return sharedGson.fromJson(row, BackupRow::class.java).let {
		it.copy(id = readId(it.id), collectionId = it.collectionId?.let(::readId))
	}
}

fun readTitle(json: JsonElement): BackupTitle? {
	val title = json.asJsonObject
	val item = title["item"]?.let { readItem(it) ?: return null }
	val show = if (item == null) readShow(title.required("show")) ?: return null else null

	return BackupTitle(item, show, readTime(title.required("savedAt")))
}

/** @return null if this version does not know its broadcaster or kind */
fun readItem(json: JsonElement): CatalogItem? {
	json.asJsonObject.requireAll(itemKeys)
	val item = sharedGson.fromJson(json, CatalogItem::class.java)

	// a choice that is not known is null, no matter what the type says
	@Suppress("SENSELESS_COMPARISON")
	return item.takeIf { it.source != null && it.kind != null && hasPossibleNumbers(json.asJsonObject) }
}

private fun readShow(json: JsonElement): MediathekShow? {
	json.asJsonObject.requireAll(showKeys)
	if (!hasPossibleNumbers(json.asJsonObject)) {
		return null
	}

	val show = sharedGson.fromJson(json, MediathekShow::class.java)
	return show.copy(duration = show.duration?.toDoubleOrNull()?.takeIf(::isPossibleLength)?.toInt()?.toString())
}

fun readProgress(json: JsonElement): BackupProgress? {
	val progress = json.asJsonObject
	val show = readShow(progress.required("show")) ?: return null
	val position = progress.number("position")
	val duration = progress.number("duration")

	return BackupProgress(show, position, duration, readTime(progress.required("playedAt")))
		.takeIf { isPossibleLength(position) && isPossibleLength(duration) }
}

fun readHistoryEntry(json: JsonElement): HistoryEntry? {
	val entry = json.asJsonObject
	entry.requireAll(historyKeys)
	val isPossible = isPossibleLength(entry.number("playedSeconds")) &&
		isPossibleLength(entry.number("length")) &&
		entry.number("share") in 0.0..1.0

	return if (isPossible) {
		sharedGson.fromJson(entry, HistoryEntry::class.java)
			.let { it.copy(id = readId(it.id), start = possibleTime(it.start), end = possibleTime(it.end)) }
	} else {
		null
	}
}

fun readCollection(json: JsonElement): BackupCollection {
	val collection = json.asJsonObject

	return BackupCollection(
		id = readId(collection.required("id").asString),
		name = collection.required("name").asString,
		createdAt = readTime(collection.required("createdAt")),
		sortOrder = sharedGson.fromJson(
			collection.required("sortOrder"), CollectionOrder::class.java
		),
		shows = collection.array("shows").mapNotNull(::readTitle)
	)
}

private fun readTime(json: JsonElement) = possibleTime(sharedGson.fromJson(json, DateTime::class.java))

/** The database reads 0 as no time at all, and some apps write 1970 if they do not know it. */
private fun possibleTime(time: DateTime): DateTime {
	return if (time.millis in 1..LATEST_MILLIS) time else DateTime(time.millis.coerceIn(1, LATEST_MILLIS))
}

/** @return in small letters like all ids of this app */
private fun readId(id: String): String = UUID.fromString(id).toString()

/** Also false if it is no number at all. */
private fun isPossibleLength(seconds: Double): Boolean = seconds in 0.0..LONGEST_SECONDS

/** The parser would silently make any other number out of one that is too large. */
private fun hasPossibleNumbers(json: JsonObject): Boolean = json.entrySet().all { (key, value) ->
	// only the size of a file in bytes can be that large
	val most = if (key == "size") Long.MAX_VALUE.toDouble() else Int.MAX_VALUE.toDouble()

	when {
		value.isJsonObject -> hasPossibleNumbers(value.asJsonObject)
		value.isJsonPrimitive && value.asJsonPrimitive.isNumber -> value.asDouble in 0.0..most
		else -> true
	}
}

private fun JsonObject.required(key: String): JsonElement = checkNotNull(get(key)?.takeIf { !it.isJsonNull }) { key }

private fun JsonObject.requireAll(keys: List<String>) = keys.forEach(::required)

private fun JsonObject.array(key: String): JsonArray = required(key).asJsonArray

private fun JsonObject.optionalArray(key: String): JsonArray? = get(key)?.takeIf { !it.isJsonNull }?.asJsonArray

/** A text with digits does not count, the iOS app does not read it either. */
private fun JsonObject.number(key: String): Double {
	check(required(key).asJsonPrimitive.isNumber) { key }
	return get(key).asDouble
}

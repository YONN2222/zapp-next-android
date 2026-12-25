package com.yonn2222.zapp.data.sync

import com.google.gson.JsonElement
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import com.google.gson.JsonPrimitive
import com.google.gson.Strictness
import com.google.gson.stream.JsonReader
import com.google.gson.stream.JsonToken
import com.yonn2222.zapp.data.backup.LATEST_MILLIS
import java.io.IOException

const val SYNC_FORMAT = "zapp-sync"

/** Goes up as soon as an app with the old number could not merge the file any more. */
const val SYNC_VERSION = 1

/** Name of the only list with a single entry, and also the id of this entry. Without a value the profile is deleted. */
const val PROFILE = "profile"

// the other lists, a newer app can have more of them
const val SAVED = "saved"
const val PROGRESS = "progress"
const val HISTORY = "history"
const val FOLLOWED = "followed"
const val COLLECTIONS = "collections"
const val COLLECTION_SHOWS = "collectionShows"
const val OWN_ROWS = "ownRows"

private const val CHANGED_AT = "changedAt"
private const val CHANGED_BY = "changedBy"
private const val VALUE = "value"

private val wholeNumber = Regex("\\d{1,13}")

/**
 * One thing of a list, for example a saved title.
 *
 * @param changedAt in milliseconds since 1970
 * @param changedBy id of the device that has changed it
 * @param value null if it was deleted
 * @param others fields next to the known ones that only a newer app understands
 */
data class SyncEntry(
	val changedAt: Long,
	val changedBy: String,
	val value: JsonObject?,
	val others: JsonObject? = null
) {
	val isDeleted: Boolean
		get() = value == null

	fun isSameChange(other: SyncEntry?): Boolean = changedAt == other?.changedAt && changedBy == other.changedBy
}

/** Entries of a list by their id. */
typealias SyncList = Map<String, SyncEntry>

/** Everything of one profile, the lists by their name. */
typealias SyncProfile = Map<String, SyncList>

/**
 * @param profiles by their id in the file, which is not the id on the device
 * @param others what is left of the file without the entries. Only a newer app understands it.
 */
data class SyncFile(val profiles: Map<String, SyncProfile> = emptyMap(), val others: JsonObject = JsonObject())

val SyncProfile.profileEntry: SyncEntry?
	get() = this[PROFILE]?.get(PROFILE)

val SyncProfile.isDeleted: Boolean
	get() = profileEntry?.isDeleted == true

class BrokenSyncFileException(cause: Throwable) : Exception("This is not a file for syncing or it is damaged.", cause)

class NewerSyncFileException : Exception("The file comes from a newer app.")

/**
 * @throws BrokenSyncFileException
 * @throws NewerSyncFileException
 */
fun readSyncFile(text: String): SyncFile {
	// a damaged file can break at any place and with any of the exceptions of the parser
	return try {
		val file = parseStrictly(text)
		check(file.remove("format").asString == SYNC_FORMAT)
		if (file.remove("version").asInt > SYNC_VERSION) {
			throw NewerSyncFileException()
		}

		val profiles = takeObjects(file["profiles"].asJsonObject) { _, profile -> takeObjects(profile, ::takeEntries) }
		SyncFile(profiles, others = file)
	} catch (e: RuntimeException) {
		throw BrokenSyncFileException(e)
	} catch (e: IOException) {
		throw BrokenSyncFileException(e)
	}
}

fun SyncFile.toJson(): String {
	val file = others.deepCopy()
	file.addProperty("format", SYNC_FORMAT)
	file.addProperty("version", SYNC_VERSION)

	val profilesJson = file.objectOf("profiles")
	profiles.forEach { (profileId, lists) ->
		val profileJson = profilesJson.objectOf(profileId)
		lists.forEach { (list, entries) ->
			val listJson = profileJson.objectOf(list)
			entries.forEach { (id, entry) -> listJson.add(id, toJson(entry)) }
		}
	}
	return file.toString()
}

/** @return null if it is missing or something else */
fun JsonObject.text(key: String): String? = (this[key] as? JsonPrimitive)?.takeIf { it.isString }?.asString

fun JsonObject.flag(key: String): Boolean? = (this[key] as? JsonPrimitive)?.takeIf { it.isBoolean }?.asBoolean

/** The iOS app does not read anything else than correct JSON either. */
private fun parseStrictly(text: String): JsonObject {
	val reader = JsonReader(text.reader()).apply { strictness = Strictness.STRICT }
	return JsonParser.parseReader(reader).asJsonObject.also { check(reader.peek() == JsonToken.END_DOCUMENT) }
}

/**
 * Reads all objects in the object. What [take] leaves of them stays, everything else is gone afterwards.
 *
 * @return without the empty ones, like after merging. Otherwise the file would seem to have changed.
 */
private fun <T> takeObjects(json: JsonObject, take: (key: String, JsonObject) -> Map<String, T>): Map<String, Map<String, T>> {
	val objects = json.entrySet().filter { it.value.isJsonObject }.associate { it.key to it.value.asJsonObject }

	return objects.mapValues { (key, value) ->
		take(key, value).also { if (value.size() == 0) json.remove(key) }
	}.filterValues { it.isNotEmpty() }
}

private fun takeEntries(list: String, json: JsonObject): SyncList {
	val entries = json.entrySet().filter { isEntry(it.value) }.map { it.key to readEntry(it.value.asJsonObject) }
	entries.forEach { (id, _) -> json.remove(id) }

	return entries.groupBy({ (id, _) -> toFileId(list, id) }, { (_, entry) -> entry })
		.mapValues { (_, sameEntries) -> sameEntries.reduce(::newest) }
}

private fun isEntry(json: JsonElement) = json is JsonObject && (json.has(CHANGED_AT) || json.has(CHANGED_BY))

private fun readEntry(json: JsonObject): SyncEntry {
	val changedAt = json[CHANGED_AT].asJsonPrimitive
	check(changedAt.isNumber && wholeNumber.matches(changedAt.asString) && changedAt.asLong <= LATEST_MILLIS)

	val value = json[VALUE]?.takeIf { !it.isJsonNull }?.asJsonObject
	val changedBy = checkNotNull(json.text(CHANGED_BY))
	listOf(CHANGED_AT, CHANGED_BY, VALUE).forEach { json.remove(it) }
	return SyncEntry(
		changedAt = changedAt.asLong,
		changedBy = changedBy,
		value = value,
		// a deletion is kept for ever, so it stays small
		others = json.takeIf { value != null && it.size() > 0 }
	)
}

private fun toJson(entry: SyncEntry) = (entry.others?.deepCopy() ?: JsonObject()).apply {
	addProperty(CHANGED_AT, entry.changedAt)
	addProperty(CHANGED_BY, entry.changedBy)
	entry.value?.let { add(VALUE, it) }
}

private fun JsonObject.objectOf(key: String): JsonObject =
	this[key] as? JsonObject ?: JsonObject().also { add(key, it) }

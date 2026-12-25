package com.yonn2222.zapp.data.catalog.orf

import com.google.gson.Gson
import com.google.gson.JsonArray
import com.google.gson.JsonElement
import com.google.gson.JsonNull
import com.google.gson.JsonObject
import com.yonn2222.zapp.data.network.parseAnswer
import java.io.IOException

/** Far deeper than the data of a page, only ends a reference to itself. */
private const val MAX_DEPTH = 30

/**
 * The data a page of ORF ON was made from. It is in one script tag as a flat list, in which objects
 * and lists only hold the positions of their values.
 */
class OrfPageData(html: String) {

	private val gson = Gson()
	private val table: JsonArray

	/** The answers the page was made from, in no special order. */
	private val blocks: List<JsonElement>

	init {
		val script = html.substringAfter("id=\"__NUXT_DATA__\"", "").substringAfter(">", "").substringBefore("</script>")
		table = parseAnswer { gson.fromJson(script, JsonArray::class.java) }

		val root = valueAt(0, depth = 0) as? JsonObject
		val data = root?.get("data") as? JsonObject ?: throw IOException("Page of ORF has no data.")
		blocks = data.entrySet().map { it.value }
	}

	/** The rows of the home page in the order of the website. */
	fun lanes(): List<OrfLane> {
		return blocks
			.filterIsInstance<JsonArray>()
			.filter { block -> (block.firstOrNull() as? JsonObject)?.has("layout") == true }
			.flatMap { block -> block.map { parse(it, OrfLane::class.java) } }
	}

	/** For example the videos of a row or of a series. */
	fun entryLists(): List<OrfList> = blocksWith("items").map { parse(it, OrfList::class.java) }

	/** @return the entry that has this field, for example `sources` for a video */
	fun entryWith(field: String): OrfEntry? {
		return blocksWith(field).firstOrNull()?.let { parse(it, OrfEntry::class.java) }
	}

	private fun <T> parse(json: JsonElement, type: Class<T>): T = parseAnswer { gson.fromJson(json, type) }

	private fun blocksWith(field: String): List<JsonObject> {
		return blocks.filterIsInstance<JsonObject>().filter { it.has(field) }
	}

	private fun valueAt(position: Int, depth: Int): JsonElement {
		if (position !in 0 until table.size() || depth > MAX_DEPTH) {
			return JsonNull.INSTANCE
		}

		return when (val value = table[position]) {
			is JsonObject -> JsonObject().apply {
				value.entrySet().forEach { (name, reference) -> add(name, valueOf(reference, depth)) }
			}
			is JsonArray -> valueOfList(value, depth)
			else -> value
		}
	}

	private fun valueOfList(list: JsonArray, depth: Int): JsonElement {
		val first = list.firstOrNull()

		// a list that starts with a text, like ["Reactive", 5], only says how the page uses one value
		if (first != null && first.isJsonPrimitive && first.asJsonPrimitive.isString) {
			return if (list.size() > 1) valueOf(list[1], depth) else JsonNull.INSTANCE
		}

		return JsonArray().apply { list.forEach { add(valueOf(it, depth)) } }
	}

	private fun valueOf(reference: JsonElement, depth: Int): JsonElement {
		val isPosition = reference.isJsonPrimitive && reference.asJsonPrimitive.isNumber
		return if (isPosition) valueAt(reference.asInt, depth + 1) else JsonNull.INSTANCE
	}
}

package com.yonn2222.zapp.data

import com.google.gson.Gson
import com.google.gson.GsonBuilder
import com.google.gson.JsonParseException
import com.google.gson.TypeAdapter
import com.google.gson.TypeAdapterFactory
import com.google.gson.reflect.TypeToken
import com.google.gson.stream.JsonReader
import com.google.gson.stream.JsonWriter
import org.joda.time.DateTime
import org.joda.time.format.ISODateTimeFormat

/** Writes like the iOS app, so a backup can be read by both: times in whole seconds, choices in lower case. */
val sharedGson: Gson = GsonBuilder()
	.registerTypeAdapter(DateTime::class.java, TimeAdapter.nullSafe())
	.registerTypeAdapterFactory(ChoiceAdapterFactory)
	.create()

/** For example "2026-12-24T20:15:00Z". */
private object TimeAdapter : TypeAdapter<DateTime>() {

	private val writer = ISODateTimeFormat.dateTimeNoMillis().withZoneUTC()
	private val reader = ISODateTimeFormat.dateTimeParser()

	override fun write(output: JsonWriter, value: DateTime) {
		output.value(writer.print(value))
	}

	override fun read(input: JsonReader): DateTime {
		val text = input.nextString()

		return try {
			reader.parseDateTime(text)
		} catch (e: IllegalArgumentException) {
			throw JsonParseException("not a time: $text", e)
		}
	}
}

/** An unknown choice becomes null, it can come from a newer app. */
private object ChoiceAdapterFactory : TypeAdapterFactory {

	override fun <T> create(gson: Gson, type: TypeToken<T>): TypeAdapter<T>? {
		val choices = type.rawType.enumConstants ?: return null

		return object : TypeAdapter<T>() {

			override fun write(output: JsonWriter, value: T) {
				output.value((value as Enum<*>).name.lowercase())
			}

			@Suppress("UNCHECKED_CAST")
			override fun read(input: JsonReader): T? {
				val name = input.nextString()
				return choices.find { (it as Enum<*>).name.equals(name, ignoreCase = true) } as T?
			}
		}.nullSafe()
	}
}

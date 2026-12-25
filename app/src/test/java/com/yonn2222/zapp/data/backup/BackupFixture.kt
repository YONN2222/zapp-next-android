package com.yonn2222.zapp.data.backup

import com.google.gson.JsonArray
import com.google.gson.JsonElement
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import com.google.gson.JsonPrimitive

/** The same file as in the tests of the iOS app. */
fun backupText(): String =
	BackupFileTest::class.java.getResource("/backup/backup.json")!!.readText().replace("\r\n", "\n")

fun BackupFile.toJson(): String = buildString { writeTo(this) }

fun readBackup(text: String): BackupFile = readBackup(text.reader())

/** Without the order of the fields, and 600 is the same as 600.0. */
fun comparable(json: String): Any = comparable(JsonParser.parseString(json))

private fun comparable(element: JsonElement): Any = when (element) {
	is JsonObject -> element.entrySet().associate { it.key to comparable(it.value) }
	is JsonArray -> element.map(::comparable)
	is JsonPrimitive -> if (element.isNumber) element.asDouble else element.asString
	else -> "null"
}

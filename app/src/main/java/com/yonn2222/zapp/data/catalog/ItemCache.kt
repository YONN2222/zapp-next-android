package com.yonn2222.zapp.data.catalog

import androidx.annotation.Keep
import com.google.gson.reflect.TypeToken
import com.yonn2222.zapp.data.JsonFile
import java.io.File
import kotlin.time.Duration.Companion.hours

private val LIFETIME = 24.hours

/** Answers of the broadcasters that are only asked for once a day, also after a restart. */
class ItemCache(file: File, private val currentMillis: () -> Long = System::currentTimeMillis) {

	@Keep
	private data class Answer(val items: List<CatalogItem>, val askedAt: Long)

	private val file = JsonFile<Map<String, Answer>>(file, object : TypeToken<Map<String, Answer>>() {}.type)
	private var answers: Map<String, Answer>? = null

	/** @return null if the broadcaster has to be asked */
	@Synchronized
	fun get(key: String): List<CatalogItem>? = freshAnswers()[key]?.items

	@Synchronized
	fun put(key: String, items: List<CatalogItem>) {
		val changed = freshAnswers() + (key to Answer(items, currentMillis()))
		answers = changed
		file.write(changed)
	}

	private fun freshAnswers(): Map<String, Answer> {
		val known = answers ?: file.read().orEmpty()
		val now = currentMillis()

		return known.filterValues { now - it.askedAt in 0 until LIFETIME.inWholeMilliseconds }.also { answers = it }
	}
}

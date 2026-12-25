package com.yonn2222.zapp.data.search

import com.yonn2222.zapp.data.catalog.CatalogItem
import java.text.Normalizer

private val ACCENTS = "\\p{Mn}+".toRegex()
private val BETWEEN_WORDS = "[^\\p{L}\\p{N}]+".toRegex()

/**
 * Broadcasters also find shows by their description or by similar words, these come last.
 *
 * @return how well the names of a show fit to the query, the best ones have the smallest number
 */
fun relevance(query: String, item: CatalogItem): Int {
	val ownName = fit(query, item.title) * 2
	// often the name of the series
	val secondName = fit(query, item.subtitle.orEmpty()) * 2 + 1
	return minOf(ownName, secondName)
}

private fun fit(query: String, name: String): Int {
	val queryWords = wordsOf(query)
	val nameWords = wordsOf(name)

	return when {
		nameWords == queryWords -> 0
		nameWords.take(queryWords.size) == queryWords -> 1
		nameWords.containsAll(queryWords) -> 2
		queryWords.all { word -> nameWords.any { word in it } } -> 3
		else -> 4
	}
}

/** "Löwenzähne" and "lowenzahne" are the same for a search. */
private fun wordsOf(text: String): List<String> {
	return Normalizer.normalize(text, Normalizer.Form.NFD)
		.replace(ACCENTS, "")
		.lowercase()
		.replace("ß", "ss")
		.split(BETWEEN_WORDS)
		.filter { it.isNotEmpty() }
}

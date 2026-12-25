package com.yonn2222.zapp.data.catalog

private val SEPARATORS = charArrayOf(' ', ':', '-', '–', '—', '|', '·', ',')

/**
 * "Spezial: Alex und der Mondstaub" for "Die Sendung mit der Maus Spezial: Alex und der Mondstaub".
 * Only for places that show the series too, long titles are cut off there before they differ.
 *
 * @param series name that may stand in front of the title
 */
fun String.withoutSeries(series: String?): String {
	val title = trim()
	val name = series?.trim().orEmpty()
	if (name.isEmpty() || !title.startsWith(name, ignoreCase = true)) return title

	val rest = title.drop(name.length)
	val ownTitle = rest.trimStart(*SEPARATORS)
	return when {
		// "Bloodline" does not belong to "Blood"
		rest.firstOrNull()?.isLetterOrDigit() == true -> title
		// "(1/4)" alone says too little
		ownTitle.isEmpty() || ownTitle.startsWith("(") -> title
		else -> ownTitle.replaceFirstChar { it.uppercase() }
	}
}

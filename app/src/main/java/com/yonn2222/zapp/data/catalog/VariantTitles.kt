package com.yonn2222.zapp.data.catalog

private val VARIANT = Regex(
	"\\((mit )?(Audiodeskription|Gebärdensprache|Hörfassung|Klare Sprache|Originalversion|OV|OmU)\\b[^)]*\\)",
	RegexOption.IGNORE_CASE
)

/** Audio description, sign language and so on are chosen in the player, never as own cards. */
fun isVariantTitle(title: String): Boolean {
	return VARIANT.containsMatchIn(title)
}

fun withoutVariant(title: String): String {
	// searching for the variant takes much longer, and this runs for every item of a page
	return if ('(' in title) title.replace(VARIANT, "") else title
}

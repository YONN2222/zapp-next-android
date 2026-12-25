package com.yonn2222.zapp.data.catalog.zdf

import androidx.annotation.Keep
import androidx.core.text.HtmlCompat
import com.yonn2222.zapp.data.live.program.StoredShow
import com.yonn2222.zapp.data.live.program.httpsOrNull
import com.yonn2222.zapp.data.live.program.parseMillis

/** Id of the main channel in the programme. */
const val ZDF_CHANNEL = "ZDF"

const val ZDF_PROGRAM_QUERY = """
query Program(${'$'}filter: EPGFilter!) {
	epg(filter: ${'$'}filter) {
		broadcasts {
			title text airtimeBegin airtimeEnd
			video { teaser { imageWithoutLogo { layouts { dim768X432 } } } }
		}
	}
}
"""

@Keep
data class ZdfProgram(val broadcasts: List<ZdfBroadcast?>?)

/** @param video null if the broadcaster has no page for the show yet */
@Keep
data class ZdfBroadcast(
	val title: String?,
	val text: String?,
	val airtimeBegin: String?,
	val airtimeEnd: String?,
	val video: ZdfVideo?
)

/** @return only shows with title and times */
fun List<ZdfProgram>.toShows(): List<StoredShow> = flatMap { it.broadcasts.orEmpty() }.mapNotNull { broadcast ->
	val title = broadcast?.title
	val start = parseMillis(broadcast?.airtimeBegin)
	val end = parseMillis(broadcast?.airtimeEnd)

	if (title == null || start == null || end == null) {
		null
	} else {
		StoredShow(
			channelId = ZDF_CHANNEL,
			title = title,
			description = broadcast.text?.let(::withoutHtml),
			start = start,
			end = end,
			imageUrl = httpsOrNull(broadcast.video?.teaser?.imageWithoutLogo?.layouts?.dim768X432)
		)
	}
}

private fun withoutHtml(text: String): String {
	return HtmlCompat.fromHtml(text, HtmlCompat.FROM_HTML_MODE_COMPACT).toString().trim()
}

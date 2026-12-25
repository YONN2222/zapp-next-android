package com.yonn2222.zapp.data.catalog.united

import com.yonn2222.zapp.data.catalog.Episode
import com.yonn2222.zapp.data.catalog.comparableTitle
import com.yonn2222.zapp.data.catalog.haveSameLength

/** 1 in "Happy Birthday (1/6)" */
private val NUMBER_IN_TITLE = Regex("""\((\d+)/\d+\)""")

private val NUMBERING =
	Regex("""\(\d+/\d+\)|\(s\d+/e\d+\)|\bstaffel \d+\b|^\W*(folge|episode|teil) \d+\b""")

private val OUTER_PUNCTUATION = Regex("""^[\s\p{P}]+|[\s\p{P}]+$""")

/**
 * Tells which episode of a series this is, whatever broadcaster it comes from.
 *
 * @param season name of the season that is the same at all broadcasters
 */
class EpisodeIdentity(val episode: Episode, val season: String, seriesTitle: String) {

	private val number = episode.number
		?: NUMBER_IN_TITLE.find(episode.item.title)?.groupValues?.get(1)?.toIntOrNull()

	/** Null if the title only repeats the series and the number, like "North and South (1/4)". */
	private val ownTitle = ownTitle(episode.item.title, seriesTitle)

	/** Whether these two episodes show that both series are the same one. */
	fun proves(other: EpisodeIdentity): Boolean {
		if (ownTitle == null && other.ownTitle == null) {
			return hasSameNumber(other) && hasSameLength(other)
		}

		return hasSameTitle(other) && (number != null && number == other.number || hasSameLength(other))
	}

	fun hasSameNumber(other: EpisodeIdentity): Boolean {
		return season == other.season && number != null && number == other.number
	}

	fun hasSameTitle(other: EpisodeIdentity): Boolean = ownTitle != null && ownTitle == other.ownTitle

	fun hasSameLength(other: EpisodeIdentity): Boolean = haveSameLength(episode.item, other.episode.item)

	/** Broadcasters count differently, so the same number can belong to another episode. */
	fun contradicts(other: EpisodeIdentity): Boolean {
		return ownTitle != null && other.ownTitle != null && ownTitle != other.ownTitle && !hasSameLength(other)
	}
}

private fun ownTitle(title: String, seriesTitle: String): String? {
	val fullTitle = comparableTitle(title)
	val series = comparableTitle(seriesTitle)
	val rest = fullTitle.removePrefix(series)
	// "Blood - Staffel 1" starts with "Blood", but "Bloodline" does not
	val startsWithSeries = rest.firstOrNull()?.isLetter() != true

	return (if (startsWithSeries) rest else fullTitle)
		.replace(NUMBERING, "")
		.replace(OUTER_PUNCTUATION, "")
		.ifEmpty { null }
}

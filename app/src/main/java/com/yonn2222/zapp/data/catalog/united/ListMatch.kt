package com.yonn2222.zapp.data.catalog.united

import com.yonn2222.zapp.data.catalog.CatalogItem
import com.yonn2222.zapp.data.catalog.CatalogItemKind
import com.yonn2222.zapp.data.catalog.ChannelTable
import com.yonn2222.zapp.data.catalog.comparableTitle
import com.yonn2222.zapp.data.catalog.isVariantTitle
import com.yonn2222.zapp.data.catalog.withoutSeries
import com.yonn2222.zapp.data.library.MediathekShow
import com.yonn2222.zapp.data.search.api.request.MediathekChannel
import com.yonn2222.zapp.data.search.api.request.QueryRequest
import kotlin.math.abs

private const val TOLERATED_SECONDS = 120

/** Shorter ones without a number or a date are often shows with the same title every day. */
private const val MINIMUM_FILM_SECONDS = 45 * 60

/** A film is repeated a few times, a show with the same title every week. */
private const val MAXIMUM_FILM_DAYS = 3
private const val SECONDS_PER_DAY = 86_400
private const val LIST_SIZE = 100

private val VARIANT_TOPICS = listOf("audiodeskription", "gebärdensprache", "originalversion")

/** "(S03/E06)" and "(6/6)" */
private val NUMBERS = Regex("""\s*\((S\d+/E\d+|\d+/\d+)\)""", RegexOption.IGNORE_CASE)
private val SEASON_AND_EPISODE = Regex("""\(S(\d+)/E(\d+)\)""", RegexOption.IGNORE_CASE)
private val PART = Regex("""\((\d+)/\d+\)""")

/** "folge 3" says nothing without its series. */
private val GENERIC_TITLE = Regex("""(folge|episode|teil)? ?\d*""")

/** Daily series have nothing else. */
private val ONLY_EPISODE = Regex("""folge \d+""")

/** "20.12.2026" and "20. dezember 2026" */
private val DATE = Regex("""\b\d{1,2}\. ?(\d{1,2}\.|\p{L}+) ?\d{4}""")

private data class EpisodeNumber(val season: Int?, val episode: Int) {

	fun isSame(other: EpisodeNumber): Boolean {
		return episode == other.episode && (season == null || other.season == null || season == other.season)
	}
}

/**
 * Finds a video of the catalog in the list of MediathekViewWeb. Nothing is found if it is not clear that
 * both are the same.
 *
 * @param offers the same video at every broadcaster that has it
 */
class ListMatch(private val offers: List<CatalogItem>, private val seriesTitle: String?, private val channelTable: ChannelTable) {

	private val item = offers.first()
	private val title = ownTitle(item.title)

	/** Those that offer the video and those whose channels it is from. */
	private val mediatheken = offers.flatMap { listOfNotNull(it.source.key, mediathekOf(it.channel.orEmpty())) }.toSet()

	/** @return null if nothing can be found, for example without a length to compare */
	fun request(): QueryRequest? {
		val seconds = item.durationSeconds ?: return null
		val channels = MediathekChannel.entries.filter { mediathekOf(it.apiId) in mediatheken }
		if (item.kind != CatalogItemKind.Video || channels.isEmpty()) return null
		val fullTitle = item.title.replace(NUMBERS, "").trim()
		// the list only answers with the newest videos, too few for the series alone
		val query = if (seriesTitle != null && GENERIC_TITLE.matches(title)) {
			"$seriesTitle ${title.replaceFirstChar { it.uppercase() }}".trim()
		} else {
			fullTitle
		}

		return QueryRequest()
			.setQueryString(query)
			.setChannels(channels)
			.apply {
				future = false
				size = LIST_SIZE
				minDurationSeconds = maxOf(1, seconds - TOLERATED_SECONDS)
				maxDurationSeconds = seconds + TOLERATED_SECONDS
			}
	}

	/** @return the own channel first, then the better file, then the newest one */
	fun best(shows: List<MediathekShow>): MediathekShow? {
		val ownChannel = channelTable.findByName(item.channel.orEmpty())

		return clearMatches(shows.filter(::hasSameTitleAndLength)).minWithOrNull(
			// false comes before true
			compareBy(
				{ channelTable.findByName(it.channel) != ownChannel },
				{ it.videoUrlHd.isNullOrEmpty() },
				{ -it.timestamp }
			)
		)
	}

	private fun hasSameTitleAndLength(show: MediathekShow): Boolean {
		val seconds = item.durationSeconds ?: return false
		val otherSeconds = show.duration?.toIntOrNull() ?: return false
		val isVariant = isVariantTitle(show.title) || VARIANT_TOPICS.any { it in show.topic.lowercase() }

		return !isVariant &&
			isSecureFile(show.videoUrl) &&
			mediathekOf(show.channel) in mediatheken &&
			abs(seconds - otherSeconds) <= TOLERATED_SECONDS &&
			title.isNotEmpty() && ownTitle(show.title) == title
	}

	private fun clearMatches(shows: List<MediathekShow>): List<MediathekShow> {
		val number = numberIn(item.title) ?: item.episodeNumber?.let { EpisodeNumber(seasonNumber(), it) }
		val hasDate = DATE.containsMatchIn(title)
		val isOnlyEpisode = ONLY_EPISODE.matches(title)

		if (item.seriesId != null || number != null || isOnlyEpisode) {
			val ofSeries = shows.filter(::belongsToSeries)
			if (hasDate) return ofSeries

			val withNumber = ofSeries.filter { hasNumber(it, number) }
			val isClear = withNumber.isEmpty() && isOnlyEpisode && isOnlyBroadcast(ofSeries)
			return if (isClear) ofSeries else withNumber
		}
		if (hasDate) return shows

		val days = shows.map { it.timestamp / SECONDS_PER_DAY }.toSet()
		val isFilm = (item.durationSeconds ?: 0) >= MINIMUM_FILM_SECONDS &&
			title != comparableTitle(seriesTitle.orEmpty()) &&
			days.size <= MAXIMUM_FILM_DAYS
		return if (isFilm) shows else emptyList()
	}

	/** "Folge 3" exists in every season, so the list must not have another video with this title. */
	private fun isOnlyBroadcast(shows: List<MediathekShow>): Boolean {
		val series = comparableTitle(seriesTitle.orEmpty())
		val hasOnlyTheTitle = numberIn(item.title) == null && shows.all { show ->
			val namesSeries = comparableTitle(show.topic) == series || comparableTitle(show.title) != title
			numberIn(show.title) == null && namesSeries
		}
		// several channels list the same broadcast
		val broadcasts = shows.map { it.timestamp / SECONDS_PER_DAY to it.duration }.toSet()

		return hasOnlyTheTitle && broadcasts.size == 1
	}

	private fun belongsToSeries(show: MediathekShow): Boolean {
		if (seriesTitle.isNullOrEmpty()) return !GENERIC_TITLE.matches(title)
		return listOf(show.topic, show.title).any { it.contains(seriesTitle, ignoreCase = true) }
	}

	private fun hasNumber(show: MediathekShow, number: EpisodeNumber?): Boolean {
		return number != null && numberIn(show.title)?.isSame(number) == true
	}

	private fun numberIn(title: String): EpisodeNumber? {
		SEASON_AND_EPISODE.find(title)?.destructured?.let { (season, episode) ->
			return EpisodeNumber(season.toInt(), episode.toInt())
		}
		return PART.find(title)?.let { EpisodeNumber(season = null, it.groupValues[1].toInt()) }
	}

	/** 3 for "Staffel 3" */
	private fun seasonNumber(): Int? = item.seasonTitle?.let { Regex("""\d+""").find(it) }?.value?.toIntOrNull()

	/** Without the series in front and the number, which are not everywhere in the title. */
	private fun ownTitle(title: String): String = comparableTitle(title.replace(NUMBERS, "").withoutSeries(seriesTitle))

	private fun mediathekOf(channel: String): String? = channelTable.findByName(channel)?.mediathek
}

fun isSecureFile(url: String?): Boolean {
	return url != null && url.startsWith("https://") && url.substringBefore('?').endsWith(".mp4", ignoreCase = true)
}

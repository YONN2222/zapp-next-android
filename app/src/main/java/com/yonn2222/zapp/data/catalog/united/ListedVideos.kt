package com.yonn2222.zapp.data.catalog.united

import com.yonn2222.zapp.data.catalog.BroadcasterRestsException
import com.yonn2222.zapp.data.catalog.Cached
import com.yonn2222.zapp.data.catalog.CatalogItem
import com.yonn2222.zapp.data.catalog.CatalogRepository
import com.yonn2222.zapp.data.catalog.ChannelFilter
import com.yonn2222.zapp.data.catalog.ChannelTable
import com.yonn2222.zapp.data.catalog.GeoBlockedException
import com.yonn2222.zapp.data.library.MediathekShow
import com.yonn2222.zapp.data.network.HttpStatusException
import com.yonn2222.zapp.data.network.TOO_MANY_REQUESTS
import com.yonn2222.zapp.data.search.api.IMediathekApiService
import java.io.IOException
import java.util.concurrent.ConcurrentHashMap
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeoutOrNull
import timber.log.Timber

private const val BLOCKED_BY_LAW = 451

/** The answer is large. */
private val LIST_TIMEOUT = 15.seconds
private val LIFETIME = 24.hours

/** The second way to a video if no broadcaster gives something that can be stored: its file from the list of the classic mode. */
class ListedVideos(
	private val api: IMediathekApiService,
	private val catalogRepository: CatalogRepository,
	private val channelTable: ChannelTable,
	private val channelFilter: () -> ChannelFilter,

	/** Where the device is, null if nobody knows. */
	private val currentCountry: suspend () -> String?,
	private val currentMillis: () -> Long = System::currentTimeMillis
) {

	/** Null for videos that are not in the list. */
	private val answers = ConcurrentHashMap<String, Cached<MediathekShow?>>()

	/**
	 * @param offers the same video at every broadcaster that has it
	 * @param errors what the broadcasters have answered
	 * @return null if it is not clear which one it is, or if it may not be used
	 */
	suspend fun find(offers: List<CatalogItem>, errors: List<Throwable>): MediathekShow? {
		if (channelFilter().isForKids || errors.any(::isRefusal) || mayBeBlockedHere(offers)) return null

		val key = offers.joinToString(" ") { it.libraryId }
		val known = answers[key]?.takeIf { it.isFresh(currentMillis(), LIFETIME) }
		val found = try {
			if (known == null) ask(offers).also { answers[key] = Cached(it, currentMillis()) } else known.value
		} catch (e: Exception) {
			currentCoroutineContext().ensureActive()
			// asked again next time
			Timber.w(e, "no answer from the list")
			null
		}

		return found?.let { catalogRepository.complete(toShow(offers.first(), it), offers.first()) }
	}

	private suspend fun ask(offers: List<CatalogItem>): MediathekShow? {
		val match = ListMatch(offers, catalogRepository.seriesTitle(offers.first()), channelTable)
		val request = match.request() ?: return null
		val answer = withTimeoutOrNull(LIST_TIMEOUT) { api.listShows(request) } ?: throw IOException("The list takes too long.")

		return match.best(answer.result?.results ?: throw IOException(answer.err ?: "Answer is empty."))
	}

	private fun toShow(item: CatalogItem, found: MediathekShow) = MediathekShow(
		apiId = item.libraryId,
		topic = catalogRepository.seriesTitle(item) ?: item.title,
		title = item.title,
		description = item.description ?: found.description,
		channel = item.channel ?: found.channel,
		timestamp = found.timestamp,
		size = found.size,
		duration = item.durationSeconds?.toString(),
		websiteUrl = found.websiteUrl,
		subtitleUrl = found.subtitleUrl,
		videoUrl = found.videoUrl,
		videoUrlLow = found.videoUrlLow?.takeIf(::isSecureFile),
		videoUrlHd = found.videoUrlHd?.takeIf(::isSecureFile)
	)

	/** Not a technical reason, so there is no second way. */
	private fun isRefusal(error: Throwable): Boolean {
		return error is GeoBlockedException ||
			error is BroadcasterRestsException ||
			error is HttpStatusException && error.code in setOf(TOO_MANY_REQUESTS, BLOCKED_BY_LAW)
	}

	/** Without a country nobody has said whether the video is blocked here. */
	private suspend fun mayBeBlockedHere(offers: List<CatalogItem>): Boolean {
		val limits = offers.mapNotNull { it.countryLimit }
		if (limits.isEmpty()) return false

		val country = currentCountry() ?: return true
		return limits.any { it.blocks(country) }
	}
}

package com.yonn2222.zapp.data.search

import com.yonn2222.zapp.data.catalog.ChannelFilter
import com.yonn2222.zapp.data.library.MediathekShow
import com.yonn2222.zapp.data.search.api.IMediathekApiService
import com.yonn2222.zapp.data.search.api.request.MediathekChannel
import com.yonn2222.zapp.data.search.api.request.QueryRequest
import java.io.IOException

private const val PAGE_SIZE = 30

/** The server refuses everything behind this position and does not count further. */
const val MAX_POSITION = 10_000

/**
 * @param totalCount null if it is unknown, at most [MAX_POSITION]
 * @param nextOffset position of the next part, null if there is none
 */
data class MediathekResults(val shows: List<MediathekShow>, val totalCount: Int?, val nextOffset: Int?)

/** Searches in the list of MediathekViewWeb, which has the shows of all channels. */
class MediathekSearch(private val api: IMediathekApiService, private val channelFilter: () -> ChannelFilter) {

	/** @param previous results so far, the next part is added to them */
	suspend fun load(request: SearchRequest, previous: MediathekResults? = null): MediathekResults {
		val channels = channelsToSearch(request.filter)
		if (channels.isEmpty()) {
			return MediathekResults(emptyList(), totalCount = 0, nextOffset = null)
		}

		val offset = previous?.nextOffset ?: 0
		val answer = api.listShows(toQueryRequest(request, channels, offset))
		val result = answer.result ?: throw IOException(answer.err ?: "Answer is empty.")
		val nextOffset = offset + PAGE_SIZE
		val hasNextPage = result.results.size == PAGE_SIZE && nextOffset + PAGE_SIZE <= MAX_POSITION
		// the server does not know this filter, so it counts all shows
		val onlyWithSubtitles = request.filter.onlyWithSubtitles
		val shows = result.results
			.filter { !onlyWithSubtitles || it.hasSubtitle }
			.map { it.copy(channel = MediathekChannel.titleOf(it.channel)) }

		return MediathekResults(
			// new shows move the pages, so one can come twice
			shows = (previous?.shows.orEmpty() + shows).distinctBy { it.apiId },
			totalCount = result.queryInfo.totalResults.takeIf { !onlyWithSubtitles },
			nextOffset = if (hasNextPage) nextOffset else null
		)
	}

	private fun channelsToSearch(filter: SearchFilter): List<MediathekChannel> {
		val channelsOn = channelFilter()

		return MediathekChannel.entries.filter { channel ->
			(filter.broadcasters.isEmpty() || channel.apiId in filter.broadcasters) &&
				channelsOn.showsChannel(channel.apiId)
		}
	}

	private fun toQueryRequest(request: SearchRequest, channels: List<MediathekChannel>, offset: Int): QueryRequest {
		val filter = request.filter

		return QueryRequest()
			.setQueryString(request.query)
			.setChannels(channels)
			.apply {
				// they would fill the start of the list with shows of the next years
				future = request.query.isNotEmpty()
				this.offset = offset
				size = PAGE_SIZE
				minDurationSeconds = (filter.minMinutes ?: 0) * 60
				maxDurationSeconds = filter.maxMinutes?.let { it * 60 }
				sortBy = sortField(request)
				sortOrder = if (request.order == SearchOrder.Shortest) "asc" else "desc"
			}
	}

	/** Without a field the server sorts by relevance, which means nothing without a query. */
	private fun sortField(request: SearchRequest): String? = when (request.order) {
		SearchOrder.Relevance -> if (request.query.isEmpty()) "timestamp" else null
		SearchOrder.Newest -> "timestamp"
		SearchOrder.Shortest, SearchOrder.Longest -> "duration"
	}
}

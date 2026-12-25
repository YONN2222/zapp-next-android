package com.yonn2222.zapp.data.catalog

import com.yonn2222.zapp.data.catalog.united.ListedVideos
import com.yonn2222.zapp.data.catalog.united.UnitedCatalog
import com.yonn2222.zapp.data.library.MediathekShow
import com.yonn2222.zapp.data.personal.SimilarShows
import com.yonn2222.zapp.data.search.api.IMediathekApiService
import com.yonn2222.zapp.data.search.api.request.QueryRequest
import com.yonn2222.zapp.data.search.api.result.MediathekAnswer
import com.yonn2222.zapp.data.search.api.result.MediathekAnswerResult
import com.yonn2222.zapp.data.search.api.result.QueryInfoResult
import com.yonn2222.zapp.data.settings.EntryOrder
import com.yonn2222.zapp.data.settings.Setting
import java.io.File

/** The tables of the app. */
val testRowGroups = RowGroups(File("src/main/assets/$ROW_GROUPS_FILE").reader())
val testChannelTable = ChannelTable(File("src/main/assets/$CHANNEL_TABLE_FILE").reader())
val testHomeFilter = HomeFilter(File("src/main/assets/$HOME_FILTER_FILE").reader(), testRowGroups)

/** Nothing is switched off. */
val everyChannel = ChannelFilter(testChannelTable)

val withoutArd = ChannelFilter(testChannelTable, EntryOrder(hiddenKeys = setOf(Broadcaster.Ard.key)))

/** Without a chosen broadcaster. */
fun testUnitedCatalog(catalog: CatalogRepository, sources: List<CatalogSource>, directory: File) = UnitedCatalog(
	catalog, sources, { everyChannel }, ItemCache(File(directory, "offers.json")), testListedVideos(catalog), Setting(emptyMap(), ::emptyMap) {}
)

/** @param shows everything the list knows */
fun testListedVideos(
	catalog: CatalogRepository,
	filter: ChannelFilter = everyChannel,
	country: String? = null,
	shows: (QueryRequest) -> List<MediathekShow> = { emptyList() }
): ListedVideos {
	val api = object : IMediathekApiService {
		override suspend fun listShows(queryRequest: QueryRequest): MediathekAnswer {
			val results = shows(queryRequest)
			return MediathekAnswer(result = MediathekAnswerResult(results, QueryInfoResult(results.size)))
		}
	}
	return ListedVideos(api, catalog, testChannelTable, { filter }, { country })
}

fun testSimilarShows(catalog: CatalogRepository, sources: List<CatalogSource>, directory: File) = SimilarShows(
	catalog, sources, testRowGroups, { everyChannel }, ItemCache(File(directory, "recommended.json"))
)

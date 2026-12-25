package com.yonn2222.zapp.data.catalog

import com.yonn2222.zapp.data.catalog.united.UnitedCatalog
import com.yonn2222.zapp.data.library.DownloadStatus
import com.yonn2222.zapp.data.library.MediathekRepository
import com.yonn2222.zapp.data.library.MediathekShow
import com.yonn2222.zapp.data.library.toCatalogItem
import com.yonn2222.zapp.player.VideoInfo
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.first
import timber.log.Timber
import java.io.IOException

sealed interface PlayableVideo {

	/** @param showId id in the library, which also knows the playback position */
	data class Saved(val showId: Int) : PlayableVideo

	/** Live streams have no progress and are never saved. */
	data class Live(val videoInfo: VideoInfo) : PlayableVideo
}

/** The download of the video is in the list, but its file has been deleted. */
class FileMissingException(val libraryId: String) : Exception("The file of the download is missing.")

/** Loads what the player needs for a catalog item. */
class VideoPreparer(
	private val catalogRepository: CatalogRepository,
	private val mediathekRepository: MediathekRepository,
	private val unitedCatalog: UnitedCatalog
) {

	/**
	 * @param item for a series the next episode is used
	 * @param stopAtMissingFile after a tap, a download whose file is gone is shown instead of played
	 * @throws FileMissingException
	 */
	suspend fun prepare(item: CatalogItem, stopAtMissingFile: Boolean = false): PlayableVideo {
		return when (item.kind) {
			CatalogItemKind.Live -> prepareLiveStream(item)
			CatalogItemKind.Video -> prepareVideo(item, stopAtMissingFile)
			CatalogItemKind.Series -> prepareVideo(findNextEpisode(item), stopAtMissingFile)
		}
	}

	/** Loads new addresses first, because those of the catalog expire. */
	suspend fun prepare(show: MediathekShow, stopAtMissingFile: Boolean = false): PlayableVideo {
		val item = show.toCatalogItem()

		return if (item == null) {
			if (stopAtMissingFile) {
				checkMissingFile(listOf(show.apiId))
			}
			PlayableVideo.Saved(mediathekRepository.persistOrUpdateShow(show).first().id)
		} else {
			prepare(item, stopAtMissingFile)
		}
	}

	private suspend fun checkMissingFile(apiIds: List<String>) {
		val isMissing = mediathekRepository.getDownloads().first()
			.find { it.mediathekShow.apiId in apiIds && it.downloadStatus == DownloadStatus.FILE_MISSING }
		if (isMissing != null) {
			throw FileMissingException(isMissing.mediathekShow.apiId)
		}
	}

	/** Another broadcaster for a video that stopped working. @return null if nobody is left */
	suspend fun prepareOther(apiId: String, triedApiIds: Set<String>): Int? {
		val show = mediathekRepository.getPersistedShowByApiId(apiId).first()?.mediathekShow
		val offers = show?.toCatalogItem()?.let(unitedCatalog::offersOf) ?: return null
		val others = offers.filter { it.libraryId !in triedApiIds }

		if (others.isEmpty()) {
			return null
		}

		return try {
			loadShow(offers.map { it.libraryId }, others)
		} catch (e: CancellationException) {
			throw e
		} catch (e: Exception) {
			Timber.w(e, "no other broadcaster can play it")
			null
		}
	}

	private suspend fun prepareVideo(video: CatalogItem, stopAtMissingFile: Boolean): PlayableVideo {
		val offers = unitedCatalog.offersOf(video)
		val ids = offers.map { it.libraryId }

		// also works without internet
		val download = ids.firstNotNullOfOrNull { id ->
			mediathekRepository.getPersistedShowByApiId(id).first()?.takeIf { it.downloadedFile != null }
		}
		if (download != null) {
			mediathekRepository.takeOverProgress(ids, download.id)
			return PlayableVideo.Saved(download.id)
		}
		if (stopAtMissingFile) {
			checkMissingFile(ids)
		}

		return PlayableVideo.Saved(loadShow(ids, offers))
	}

	/** @return id of the show of the best offer, which now has the progress of all of them */
	private suspend fun loadShow(allApiIds: List<String>, offers: List<CatalogItem>): Int {
		val show = unitedCatalog.loadBest(offers)
		val showId = mediathekRepository.persistOrUpdateShow(show).first().id

		if (allApiIds.size > 1) {
			mediathekRepository.takeOverProgress(allApiIds, showId)
		}
		return showId
	}

	private suspend fun prepareLiveStream(item: CatalogItem): PlayableVideo {
		val stream = catalogRepository.loadVideo(item)

		return PlayableVideo.Live(
			VideoInfo(title = item.title, url = stream.hlsUrl ?: stream.videoUrl, subtitle = item.channel)
		)
	}

	private suspend fun findNextEpisode(series: CatalogItem): CatalogItem {
		val lastWatched = mediathekRepository.getLastWatchedEpisode(series.libraryId).first()
		val next = startedEpisode(lastWatched)
			?: catalogRepository.findNextEpisode(catalogRepository.loadSeries(series), lastWatched)

		return next?.episode?.item ?: throw IOException("Series has no episodes.")
	}
}

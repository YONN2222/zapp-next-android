package com.yonn2222.zapp.ui.details

import com.yonn2222.zapp.data.catalog.Broadcaster
import com.yonn2222.zapp.data.catalog.CatalogItem
import com.yonn2222.zapp.data.catalog.united.SeriesOffer
import com.yonn2222.zapp.data.catalog.united.UnitedEpisode
import com.yonn2222.zapp.data.catalog.united.UnitedSeason
import com.yonn2222.zapp.data.library.MediathekShow
import com.yonn2222.zapp.data.library.PersistedMediathekShow
import com.yonn2222.zapp.ui.download.DownloadOffer
import org.joda.time.DateTime

data class DetailsState(
	val item: CatalogItem,
	val isLoading: Boolean = true,

	/** Why the page or the video can not be loaded. */
	val error: Exception? = null,
	val isSaved: Boolean = false,

	/** A finished download can be played without internet. */
	val isDownloaded: Boolean = false,

	/** For the video the play button starts. */
	val downloadOffer: DownloadOffer = DownloadOffer.Loading,

	/** Started shows of the library by their id, the last played one first. */
	val startedShows: Map<String, PersistedMediathekShow> = emptyMap(),

	/** The entry of every broadcaster, the opened one first. */
	val offers: List<CatalogItem> = listOf(item),

	/** Broadcaster the play button uses, null until it is known. */
	val playingSource: Broadcaster? = null,

	/** End of the video the play button starts. */
	val availableUntil: DateTime? = item.availableUntil,

	/** Page of that video at its broadcaster, null until it is known. */
	val websiteUrl: String? = null,

	/** "Mehr davon", empty if there are too few. */
	val related: List<CatalogItem> = emptyList(),

	// only for series
	val seriesOffers: List<SeriesOffer> = emptyList(),
	val seasons: List<UnitedSeason> = emptyList(),
	val nextEpisode: UnitedEpisode? = null,
	val chosenSeasonTitle: String? = null,
	val isLoadingEpisodes: Boolean = false,
	val haveEpisodesFailed: Boolean = false
) {
	val season: UnitedSeason?
		get() = seasons.find { it.title == chosenSeasonTitle } ?: seasons.firstOrNull()

	/** With what is known about the video the play button starts. The first one plays, but any of them can be downloaded. */
	fun playing(shows: List<MediathekShow>): DetailsState {
		val show = shows.first()

		return copy(
			playingSource = Broadcaster.entries.find { show.apiId.startsWith("${it.key}:") },
			availableUntil = show.availableUntil,
			websiteUrl = show.websiteUrl,
			downloadOffer = if (nextEpisode?.isBlocked == true) DownloadOffer.None else DownloadOffer.of(shows)
		)
	}

	/** Ids of what the play button starts, at every broadcaster. */
	val playIds: List<String>
		get() = nextEpisode?.libraryIds ?: offers.map { it.libraryId }

	/** The one of these videos that was played last, whoever played it. */
	fun lastStarted(libraryIds: List<String>): PersistedMediathekShow? {
		return startedShows.values.find { it.mediathekShow.apiId in libraryIds }
	}
}

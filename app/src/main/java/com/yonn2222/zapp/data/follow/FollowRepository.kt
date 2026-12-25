package com.yonn2222.zapp.data.follow

import androidx.annotation.Keep
import com.yonn2222.zapp.data.catalog.CatalogItem
import com.yonn2222.zapp.data.catalog.CatalogRepository
import com.yonn2222.zapp.data.catalog.Episode
import com.yonn2222.zapp.data.catalog.loadNewestEpisodes
import com.yonn2222.zapp.data.settings.Setting
import kotlinx.coroutines.flow.StateFlow

/** Enough for all episodes of a season and for several weeks of a daily show. */
private const val MAX_KNOWN_EPISODES = 200

/** The worker has a repository of its own, and the sync and the backup change the same stored list too. */
val followedSeriesLock = Any()

/** @param knownEpisodeIds null until the episodes have been loaded for the first time */
@Keep
data class FollowedSeries(val item: CatalogItem, val knownEpisodeIds: List<String>? = null)

/** Series whose new episodes the user wants to know about. */
class FollowRepository(
	private val setting: Setting<List<FollowedSeries>>,
	private val catalogRepository: CatalogRepository
) {

	val series: StateFlow<List<FollowedSeries>> = setting.value

	/** Follows the series or stops following it. */
	fun toggle(item: CatalogItem) = synchronized(followedSeriesLock) {
		setting.reload()
		val others = series.value.filter { it.item.libraryId != item.libraryId }
		setting.set(if (others.size < series.value.size) others else others + FollowedSeries(item))
	}

	/**
	 * Remembers the episodes, so each one is only reported once.
	 *
	 * @return episodes that have appeared since the last call, the newest first. None while the broadcaster is switched off.
	 */
	suspend fun findNewEpisodes(followed: FollowedSeries): List<Episode> {
		if (!catalogRepository.isSwitchedOn(followed.item.source)) {
			return emptyList()
		}

		val episodes = catalogRepository.loadNewestEpisodes(followed.item)
		val known = followed.knownEpisodeIds

		remember(followed.item, episodes.map { it.item.libraryId })

		// older episodes can come back, they are not new
		return if (known == null) emptyList() else episodes.takeWhile { it.item.libraryId !in known }
	}

	/** The user can have stopped following the series while its episodes were loaded. */
	private fun remember(item: CatalogItem, episodeIds: List<String>) = synchronized(followedSeriesLock) {
		setting.reload()
		setting.set(
			series.value.map { followed ->
				if (followed.item.libraryId == item.libraryId) {
					val ids = (episodeIds + followed.knownEpisodeIds.orEmpty()).distinct()
					followed.copy(knownEpisodeIds = ids.take(MAX_KNOWN_EPISODES))
				} else {
					followed
				}
			}
		)
	}
}

package com.yonn2222.zapp.data.search

import com.yonn2222.zapp.data.catalog.AgeBlockedException
import com.yonn2222.zapp.data.catalog.Broadcaster
import com.yonn2222.zapp.data.catalog.CatalogItem
import com.yonn2222.zapp.data.catalog.CatalogItemKind
import com.yonn2222.zapp.data.catalog.CatalogRepository
import com.yonn2222.zapp.data.catalog.GeoBlockedException
import com.yonn2222.zapp.data.library.MediathekShow
import com.yonn2222.zapp.data.network.HttpStatusException
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.CancellationException
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import timber.log.Timber

/** MediathekViewWeb has no images, so the broadcaster of the show is asked for them. */
class ShowImages(private val catalogRepository: CatalogRepository) {

	/** An empty address means that there is no image, so nobody is asked again until the app starts anew. */
	private val urls = ConcurrentHashMap<String, String>()

	/** @return null if the broadcaster is not part of the catalog, is switched off or has no image */
	suspend fun loadUrl(show: MediathekShow): String? {
		urls[show.apiId]?.let { url -> return url.ifEmpty { null } }
		val item = show.itemOfBroadcaster() ?: return null
		if (!catalogRepository.isSwitchedOn(item.source)) {
			return null
		}

		return try {
			catalogRepository.loadVideo(item).imageUrl.also { urls[show.apiId] = it.orEmpty() }
		} catch (e: CancellationException) {
			throw e
		} catch (e: Exception) {
			Timber.w(e, "no image for %s", show.websiteUrl)
			if (e is GeoBlockedException || e is AgeBlockedException || (e as? HttpStatusException)?.code == 404) urls[show.apiId] = ""
			null
		}
	}
}

/** The address of its website names the broadcaster of a show and its id there. */
fun MediathekShow.itemOfBroadcaster(): CatalogItem? {
	val website = websiteUrl?.toHttpUrlOrNull() ?: return null
	val path = website.pathSegments.filter { it.isNotEmpty() }
	val (source, id) = when (website.host) {
		"www.ardmediathek.de" -> Broadcaster.Ard to path.lastOrNull()
		"www.zdf.de" -> Broadcaster.Zdf to path.lastOrNull()?.removeSuffix(".html")
		"www.arte.tv" -> Broadcaster.Arte to path.getOrNull(2)
		else -> return null
	}

	return CatalogItem(
		id = id ?: return null,
		source = source,
		kind = CatalogItemKind.Video,
		title = title,
		detailsUrl = if (source == Broadcaster.Ard) {
			"https://api.ardmediathek.de/page-gateway/pages/ard/item/$id"
		} else {
			null
		}
	)
}

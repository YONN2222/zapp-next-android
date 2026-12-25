package com.yonn2222.zapp.data.network

import coil3.Extras
import coil3.ImageLoader
import coil3.Uri
import coil3.fetch.FetchResult
import coil3.fetch.Fetcher
import coil3.fetch.SourceFetchResult
import coil3.getExtra
import coil3.network.HttpException
import coil3.request.Options
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.isActive

/** Set for pictures that are not on the screen yet. */
val LOADED_AHEAD = Extras.Key(default = false)

/** Stored pictures are read at once, all others wait for their turn in the [queue]. */
class PictureFetcher(
	private val network: Fetcher,
	private val queue: PictureQueue,
	private val url: Uri,
	private val options: Options,
	private val imageLoader: ImageLoader
) : Fetcher {

	class Factory(private val network: Fetcher.Factory<Uri>, private val queue: PictureQueue) : Fetcher.Factory<Uri> {

		override fun create(data: Uri, options: Options, imageLoader: ImageLoader): Fetcher? {
			return network.create(data, options, imageLoader)?.let { PictureFetcher(it, queue, data, options, imageLoader) }
		}
	}

	override suspend fun fetch(): FetchResult? {
		if (isStored()) {
			return network.fetch()
		}

		val result = queue.load(url.authority.orEmpty(), options.getExtra(LOADED_AHEAD), ::request)
		// it is stored now, but nobody reads it any more
		if (!currentCoroutineContext().isActive) (result as? SourceFetchResult)?.source?.close()

		return result
	}

	private suspend fun request(): FetchResult? {
		try {
			return network.fetch()
		} catch (e: HttpException) {
			throw if (e.response.code == TOO_MANY_REQUESTS) TooManyRequestsException() else e
		}
	}

	private fun isStored(): Boolean {
		val snapshot = imageLoader.diskCache?.openSnapshot(options.diskCacheKey ?: url.toString())
		snapshot?.close()
		return snapshot != null
	}
}

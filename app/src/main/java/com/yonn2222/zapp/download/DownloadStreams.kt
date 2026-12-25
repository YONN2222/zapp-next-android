package com.yonn2222.zapp.download

import android.content.Context
import androidx.core.net.toUri
import androidx.media3.database.StandaloneDatabaseProvider
import androidx.media3.common.StreamKey
import androidx.media3.datasource.HttpDataSource
import androidx.media3.datasource.cache.Cache
import androidx.media3.datasource.cache.CacheDataSource
import androidx.media3.datasource.cache.NoOpCacheEvictor
import androidx.media3.datasource.cache.SimpleCache
import androidx.media3.datasource.okhttp.OkHttpDataSource
import androidx.media3.exoplayer.hls.offline.HlsDownloader
import androidx.media3.exoplayer.hls.playlist.HlsMediaPlaylist
import androidx.media3.exoplayer.hls.playlist.HlsMultivariantPlaylist
import androidx.media3.exoplayer.hls.playlist.HlsPlaylistParser
import androidx.media3.exoplayer.offline.Downloader
import com.yonn2222.zapp.data.library.Quality
import com.yonn2222.zapp.data.network.loadText
import com.yonn2222.zapp.data.network.retryAfter
import com.yonn2222.zapp.data.settings.AppSettings
import com.yonn2222.zapp.data.settings.AudioChoice
import java.io.File
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.job
import kotlinx.coroutines.launch
import okhttp3.OkHttpClient
import okhttp3.Request

/** The parts of all stored streams. There must be only one for the whole app. */
fun createStreamCache(context: Context): Cache = SimpleCache(
	// the cache directory can be emptied, and a backup would be far too large
	File(context.noBackupFilesDir, "streams"),
	NoOpCacheEvictor(),
	StandaloneDatabaseProvider(context)
)

/** Stores videos the broadcaster only offers as adaptive stream. */
class DownloadStreams(
	private val httpClient: OkHttpClient,
	private val settings: AppSettings,
	getCache: () -> Cache
) {

	/** Opening it takes a moment, so not before it is needed. */
	private val cache by lazy(getCache)

	/** Downloads that can still write, by the address of their stream. */
	private val runningJobs = ConcurrentHashMap<String, Job>()

	/**
	 * Asks the broadcaster which parts the stream has.
	 *
	 * @throws DownloadFailedException if it is encrypted or live
	 */
	suspend fun choose(address: String, quality: Quality): StoredStream {
		val text = httpClient.loadText(Request.Builder().url(address).build())
		val playlist = HlsPlaylistParser().parse(address.toUri(), text.byteInputStream())

		val isStorable = when (playlist) {
			is HlsMultivariantPlaylist -> playlist.sessionKeyDrmInitData.isEmpty()
			is HlsMediaPlaylist -> playlist.hasEndTag && playlist.protectionSchemes == null
			else -> false
		}
		if (!isStorable) {
			throw DownloadFailedException(DownloadError.Gone)
		}

		val keys = if (playlist is HlsMultivariantPlaylist) {
			chooseStreamKeys(playlist, quality, settings.audio.value.value == AudioChoice.Original)
		} else {
			emptyList()
		}
		if (playlist is HlsMultivariantPlaylist && isPictureProtected(playlist, keys)) {
			throw DownloadFailedException(DownloadError.Gone)
		}
		return StoredStream(address, keys)
	}

	/** Not every protected stream already says so in its main playlist. */
	private suspend fun isPictureProtected(playlist: HlsMultivariantPlaylist, keys: List<StreamKey>): Boolean {
		val picture = keys.first { it.groupIndex == HlsMultivariantPlaylist.GROUP_INDEX_VARIANT }
		val address = playlist.variants[picture.streamIndex].url
		val text = httpClient.loadText(Request.Builder().url(address.toString()).build())
		val parts = HlsPlaylistParser(playlist, null).parse(address, text.byteInputStream())

		return (parts as? HlsMediaPlaylist)?.protectionSchemes != null
	}

	/** Goes on where it has stopped if some parts are already there. */
	suspend fun load(stream: StoredStream, onProgress: Downloader.ProgressListener) = coroutineScope {
		val downloader = createDownloader(stream)
		val job = coroutineContext.job
		runningJobs[stream.address] = job

		// loading blocks, only this ends it at once
		val canceller = launch {
			try {
				awaitCancellation()
			} finally {
				downloader.cancel()
			}
		}

		try {
			downloader.download(onProgress)
		} catch (e: InterruptedException) {
			throw CancellationException("Download was stopped.", e)
		} catch (e: HttpDataSource.InvalidResponseCodeException) {
			val wait = retryAfter(e.headerFields["Retry-After"]?.firstOrNull())
			throw DownloadFailedException(DownloadError.ofHttpStatus(e.responseCode), e, wait)
		} catch (e: Cache.CacheException) {
			throw DownloadFailedException(DownloadError.Storage, e)
		} finally {
			runningJobs.remove(stream.address, job)
		}

		// a stopped download returns as if it was complete
		ensureActive()
		canceller.cancel()
	}

	/** A running download must have been stopped before. */
	suspend fun delete(stream: StoredStream) {
		// its last part would stay behind otherwise
		runningJobs[stream.address]?.join()
		createDownloader(stream).remove()
	}

	/** @return true if nothing of the stream is there, for example after moving to a new phone */
	fun isDeleted(stream: StoredStream): Boolean = cache.getCachedSpans(stream.address).isEmpty()

	private fun createDownloader(stream: StoredStream): HlsDownloader {
		val dataSourceFactory = CacheDataSource.Factory()
			.setCache(cache)
			.setUpstreamDataSourceFactory(OkHttpDataSource.Factory(httpClient))

		return HlsDownloader.Factory(dataSourceFactory).create(stream.toMediaItem())
	}
}

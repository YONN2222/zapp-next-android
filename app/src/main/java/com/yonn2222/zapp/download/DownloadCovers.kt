package com.yonn2222.zapp.download

import android.content.Context
import coil3.SingletonImageLoader
import coil3.request.CachePolicy
import coil3.request.ImageRequest
import coil3.request.SuccessResult
import java.io.File
import java.io.IOException
import timber.log.Timber

/** Enough for every card, also on a television. */
private const val COVER_PIXELS = 640

/**
 * One picture per downloaded show, so that it is there without a network. The cache of the pictures
 * can lose it at any time.
 *
 * @param copyPicture writes the picture of an address into a file, leaves it empty if there is none
 */
class DownloadCovers(
	private val folder: File,
	private val copyPicture: suspend (url: String, target: File) -> Unit
) {

	fun find(showId: Int): File? = fileOf(showId).takeIf { it.exists() }

	/** Does nothing if it is there already. Without a network it is tried again the next time. */
	suspend fun keep(showId: Int, url: String?) {
		if (url == null || find(showId) != null) {
			return
		}

		try {
			folder.mkdirs()
			// a half written picture must never count
			val part = File.createTempFile("cover", null, folder)
			try {
				copyPicture(url, part)
				if (part.length() > 0) {
					part.renameTo(fileOf(showId))
				}
			} finally {
				part.delete()
			}
		} catch (e: IOException) {
			Timber.w(e)
		}
	}

	fun delete(showId: Int) {
		fileOf(showId).delete()
	}

	private fun fileOf(showId: Int) = File(folder, "$showId")
}

/** Its folder is never part of a backup of the system. */
fun createDownloadCovers(context: Context) = DownloadCovers(File(context.noBackupFilesDir, "covers")) { url, target ->
	val loader = SingletonImageLoader.get(context)
	val request = ImageRequest.Builder(context)
		.data(url)
		// only the disk cache has the file
		.memoryCachePolicy(CachePolicy.DISABLED)
		.size(COVER_PIXELS)
		.build()

	// the picture is loaded in a smaller size, which has another address
	val key = (loader.execute(request) as? SuccessResult)?.diskCacheKey ?: return@DownloadCovers
	loader.diskCache?.openSnapshot(key)?.use { it.data.toFile().copyTo(target, overwrite = true) }
}

package com.yonn2222.zapp.data

import coil3.ImageLoader
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Everything that can be loaded again: pictures, rows of home and the programme. Downloads, the
 * library and settings are stored elsewhere.
 *
 * @param directory cache directory of the app
 */
class CacheStorage(private val directory: File, private val getImageLoader: () -> ImageLoader) {

	suspend fun size(): Long = withContext(Dispatchers.IO) {
		directory.walkBottomUp().filter { it.isFile }.sumOf { it.length() }
	}

	suspend fun clear() = withContext(Dispatchers.IO) {
		val imageLoader = getImageLoader()
		// it keeps its files open, so it has to delete them on its own
		val imageDirectory = imageLoader.diskCache?.directory?.toFile()
		imageLoader.diskCache?.clear()
		imageLoader.memoryCache?.clear()

		directory.listFiles().orEmpty()
			.filter { it != imageDirectory }
			.forEach { it.deleteRecursively() }
	}
}

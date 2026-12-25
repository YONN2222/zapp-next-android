package com.yonn2222.zapp.download

import android.content.ContentValues
import android.content.Context
import android.media.MediaScannerConnection
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.annotation.RequiresApi
import androidx.core.net.toUri
import com.yonn2222.zapp.data.library.MediathekShow
import com.yonn2222.zapp.data.library.Quality
import com.yonn2222.zapp.data.settings.AppSettings
import java.io.File
import java.io.FileNotFoundException
import java.io.FileOutputStream
import java.io.IOException
import java.io.OutputStream
import java.util.UUID
import timber.log.Timber

/**
 * Files of downloaded videos. Their path is an address of the media store since Android 10 and the
 * path of a normal file before.
 */
class DownloadFiles(
	private val context: Context,
	private val settings: AppSettings
) {

	private val resolver = context.contentResolver

	/** @return path of a new file nobody else uses */
	fun create(show: MediathekShow, quality: Quality): String {
		return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
			createInMediaStore(show).toString()
		} else {
			createInMediaFolder(show.getDownloadFileName(quality)).absolutePath
		}
	}

	/** @return size in bytes, 0 if the file does not exist */
	fun size(path: String): Long {
		return try {
			if (path.isInMediaStore) {
				resolver.openFileDescriptor(path.toUri(), "r")?.use { it.statSize } ?: 0
			} else {
				File(path).length()
			}
		} catch (e: FileNotFoundException) {
			0
		} catch (e: SecurityException) {
			// it belongs to another installation, the list has come here with the data of an old device
			0
		} catch (e: IllegalArgumentException) {
			// the sd card has been removed
			0
		}
	}

	fun open(path: String, append: Boolean): OutputStream {
		return if (path.isInMediaStore) {
			// "w" alone would keep the end of a longer file
			resolver.openOutputStream(path.toUri(), if (append) "wa" else "wt")
				?: throw IOException("The media store does not open the file.")
		} else {
			FileOutputStream(path, append)
		}
	}

	/** Shows the complete file to other apps. */
	fun publish(path: String) {
		if (path.isInMediaStore) {
			val values = ContentValues().apply { put(MediaStore.Video.Media.IS_PENDING, 0) }
			resolver.update(path.toUri(), values, null, null)
		} else {
			tellMediaScanner(path)
		}
	}

	fun delete(path: String) {
		if (path.isInMediaStore) {
			try {
				resolver.delete(path.toUri(), null, null)
			} catch (e: SecurityException) {
				// the user has already deleted it
				Timber.i(e)
			} catch (e: IllegalArgumentException) {
				// the sd card has been removed
				Timber.w(e)
			}
		} else {
			File(path).delete()
			tellMediaScanner(path)
		}
	}

	/**
	 * @param expectedBytes of the complete file, 0 if unknown
	 * @return true if the file was deleted or cut outside of the app, false if only its SD card is gone
	 */
	fun isMissing(path: String, expectedBytes: Long): Boolean {
		if (path.isInMediaStore) {
			return !isOnRemovedSdCard(path) && (!isKnownToMediaStore(path) || !isComplete(path, expectedBytes))
		}

		return !isComplete(path, expectedBytes) &&
			Environment.getExternalStorageState(File(path)) == Environment.MEDIA_MOUNTED
	}

	/** @param expectedBytes of the complete file, 0 if unknown */
	fun isComplete(path: String, expectedBytes: Long): Boolean = size(path) >= expectedBytes.coerceAtLeast(1)

	private fun isOnRemovedSdCard(path: String): Boolean {
		if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
			return false
		}

		val volume = MediaStore.getVolumeName(path.toUri())
		return volume != MediaStore.VOLUME_EXTERNAL && volume !in MediaStore.getExternalVolumeNames(context)
	}

	private fun isKnownToMediaStore(path: String): Boolean {
		return try {
			resolver.query(path.toUri(), arrayOf(MediaStore.Video.Media._ID), null, null, null)
				?.use { it.count == 1 } == true
		} catch (e: IllegalArgumentException) {
			// the sd card has been removed
			false
		}
	}

	private fun createInMediaFolder(fileName: String): File {
		val folders = context.externalMediaDirs
		val sdCard = folders.getOrNull(1)
			?.takeIf { settings.downloadsToSdCard.value.value }
			?.takeIf { Environment.getExternalStorageState(it) == Environment.MEDIA_MOUNTED }
		val folder = sdCard ?: folders.firstOrNull() ?: throw IOException("There is no storage.")

		// many episodes have the same title
		val file = File(folder, fileName).takeIf { it.createNewFile() }
			?: File(folder, "${shortRandomText()} $fileName")

		file.createNewFile()
		return file
	}

	@RequiresApi(Build.VERSION_CODES.Q)
	private fun createInMediaStore(show: MediathekShow): Uri {
		val sdCard = MediaStore.getExternalVolumeNames(context)
			.find { it != MediaStore.VOLUME_EXTERNAL_PRIMARY }
			?.takeIf { settings.downloadsToSdCard.value.value }

		return sdCard?.let { createInVolume(it, show) }
			// also if the sd card is not writable
			?: createInVolume(MediaStore.VOLUME_EXTERNAL_PRIMARY, show)
			?: throw IOException("The media store does not create a file.")
	}

	@RequiresApi(Build.VERSION_CODES.Q)
	private fun createInVolume(volumeName: String, show: MediathekShow): Uri? {
		val videos = MediaStore.Video.Media.getContentUri(volumeName)
		val values = ContentValues().apply {
			put(MediaStore.Video.Media.DISPLAY_NAME, show.title)
			put(MediaStore.Video.Media.DESCRIPTION, show.description)
			put(MediaStore.Video.Media.CATEGORY, show.channel)
			put(MediaStore.Video.Media.RELATIVE_PATH, "Movies/Zapp")
			put(MediaStore.Video.Media.MIME_TYPE, "video/mp4")
			put(MediaStore.Video.Media.IS_PENDING, 1)
		}

		resolver.insert(videos, values)?.let { return it }

		// a file with this name exists, but the app has no right to see it any more
		values.put(MediaStore.Video.Media.DISPLAY_NAME, "${show.title} (${shortRandomText()})")
		return resolver.insert(videos, values)
	}

	private fun tellMediaScanner(path: String) {
		MediaScannerConnection.scanFile(context, arrayOf(path), arrayOf("video/*"), null)
	}

	private fun shortRandomText() = UUID.randomUUID().toString().take(5)

	private val String.isInMediaStore: Boolean
		get() = startsWith("content:/")
}

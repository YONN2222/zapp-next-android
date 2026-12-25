package com.yonn2222.zapp.download

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.os.Build
import android.os.StatFs
import android.provider.MediaStore
import androidx.core.content.getSystemService
import androidx.core.net.toUri
import com.yonn2222.zapp.data.library.DownloadStatus
import java.io.File
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow

/** The system needs some space for itself. */
private const val RESERVED_BYTES = 200_000_000L

/**
 * What a download needs from the device. Tests replace the values.
 *
 * @param freeBytes at the place of a download, null if the system does not say it
 * @param bytesOfOthers what the other running downloads still have to load
 * @param networkChanges emits whenever the answers about the network can be different
 */
class DownloadConditions(
	private val isConnected: () -> Boolean,
	private val isMetered: () -> Boolean,
	private val freeBytes: (path: String) -> Long?,
	private val bytesOfOthers: suspend (showId: Int) -> Long,
	val networkChanges: Flow<Unit>
) {

	/** @param bytes the download itself still has to load */
	suspend fun lacksSpace(showId: Int, path: String, bytes: Long): Boolean {
		val free = freeBytes(path) ?: return false
		// Downloads on an sd card count too, although they need no space here
		return free < bytes + bytesOfOthers(showId) + RESERVED_BYTES
	}

	/** @return why a download does not run yet, [DownloadStatus.QUEUED] if nothing is in its way */
	suspend fun waitingStatus(showId: Int, path: String, missingBytes: Long, onlyOnWifi: Boolean): DownloadStatus {
		val isOnline = isConnected()

		return when {
			lacksSpace(showId, path, missingBytes) -> DownloadStatus.WAITING_FOR_SPACE
			onlyOnWifi && (!isOnline || isMetered()) -> DownloadStatus.WAITING_FOR_WIFI
			!isOnline -> DownloadStatus.WAITING_FOR_INTERNET
			else -> DownloadStatus.QUEUED
		}
	}
}

fun createDownloadConditions(context: Context, bytesOfOthers: suspend (showId: Int) -> Long): DownloadConditions {
	val connectivity = context.getSystemService<ConnectivityManager>()!!

	return DownloadConditions(
		isConnected = { connectivity.activeNetwork != null },
		isMetered = { connectivity.isActiveNetworkMetered },
		freeBytes = { path -> freeBytesAt(context, path) },
		bytesOfOthers = bytesOfOthers,
		networkChanges = networkChanges(connectivity)
	)
}

private fun networkChanges(connectivity: ConnectivityManager): Flow<Unit> = callbackFlow {
	val callback = object : ConnectivityManager.NetworkCallback() {
		override fun onCapabilitiesChanged(network: Network, capabilities: NetworkCapabilities) {
			trySend(Unit)
		}

		override fun onLost(network: Network) {
			trySend(Unit)
		}
	}

	if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
		connectivity.registerDefaultNetworkCallback(callback)
	} else {
		connectivity.registerNetworkCallback(NetworkRequest.Builder().build(), callback)
	}
	awaitClose { connectivity.unregisterNetworkCallback(callback) }
}

private fun freeBytesAt(context: Context, path: String): Long? {
	val folder = when {
		StoredStream.fromPath(path) != null -> context.noBackupFilesDir
		path.startsWith("content:/") -> mediaStoreFolder(context, path)
		else -> File(path).parentFile
	} ?: return null

	return try {
		StatFs(folder.path).availableBytes
	} catch (e: IllegalArgumentException) {
		// the sd card has been removed
		null
	}
}

/** A folder of the app on the same storage as the file of the media store. */
private fun mediaStoreFolder(context: Context, path: String): File? {
	val folders = context.getExternalFilesDirs(null).filterNotNull()
	if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
		return folders.firstOrNull()
	}

	// the folder of an sd card has the name of its volume in its path
	val volume = MediaStore.getVolumeName(path.toUri())
	return folders.find { it.path.contains(volume, ignoreCase = true) } ?: folders.firstOrNull()
}

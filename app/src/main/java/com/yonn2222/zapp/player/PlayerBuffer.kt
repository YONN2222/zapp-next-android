package com.yonn2222.zapp.player

import android.app.ActivityManager
import android.content.Context
import android.os.Build
import androidx.core.content.getSystemService
import androidx.media3.common.C
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.LoadControl
import androidx.media3.exoplayer.upstream.DefaultAllocator

private const val MIN_AHEAD_MILLIS = 60_000
private const val MAX_AHEAD_MILLIS = 120_000
private const val MOBILE_AHEAD_MICROS = 30_000_000L
private const val MEGABYTE = 1024 * 1024

/**
 * How much of a video is kept in memory.
 *
 * @param bytes limit for both together
 */
data class BufferSize(val behindMillis: Int, val bytes: Int)

/** @param memoryClass megabytes the system allows this app to use */
fun bufferSize(memoryClass: Int, isSmallDevice: Boolean): BufferSize {
	return if (isSmallDevice) {
		BufferSize(behindMillis = 10_000, bytes = (memoryClass / 5).coerceIn(12, 24) * MEGABYTE)
	} else {
		BufferSize(behindMillis = 30_000, bytes = (memoryClass / 3).coerceIn(24, 128) * MEGABYTE)
	}
}

fun bufferSize(context: Context): BufferSize {
	val activityManager = context.getSystemService<ActivityManager>()!!
	val isAndroid6 = Build.VERSION.SDK_INT == Build.VERSION_CODES.M

	return bufferSize(activityManager.memoryClass, isSmallDevice = activityManager.isLowRamDevice || isAndroid6)
}

/** Loads less ahead on mobile data and keeps what was just played, so short jumps back load nothing. */
class PlayerBuffer(size: BufferSize, private val isOnMobileData: () -> Boolean) : DefaultLoadControl(
	DefaultAllocator(true, C.DEFAULT_BUFFER_SEGMENT_SIZE),
	MIN_AHEAD_MILLIS,
	DEFAULT_MIN_BUFFER_FOR_LOCAL_PLAYBACK_MS,
	MAX_AHEAD_MILLIS,
	DEFAULT_MAX_BUFFER_FOR_LOCAL_PLAYBACK_MS,
	DEFAULT_BUFFER_FOR_PLAYBACK_MS,
	DEFAULT_BUFFER_FOR_PLAYBACK_FOR_LOCAL_PLAYBACK_MS,
	DEFAULT_BUFFER_FOR_PLAYBACK_AFTER_REBUFFER_MS,
	DEFAULT_BUFFER_FOR_PLAYBACK_AFTER_REBUFFER_FOR_LOCAL_PLAYBACK_MS,
	size.bytes,
	DEFAULT_PRIORITIZE_TIME_OVER_SIZE_THRESHOLDS,
	DEFAULT_PRIORITIZE_TIME_OVER_SIZE_THRESHOLDS_FOR_LOCAL_PLAYBACK,
	size.behindMillis,
	true
) {

	override fun shouldContinueLoading(parameters: LoadControl.Parameters): Boolean {
		val hasEnoughForMobileData = parameters.bufferedDurationUs >= MOBILE_AHEAD_MICROS && isOnMobileData()

		return !hasEnoughForMobileData && super.shouldContinueLoading(parameters)
	}
}

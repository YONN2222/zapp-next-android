package com.yonn2222.zapp.data.live.program

import kotlin.math.ceil
import org.joda.time.DateTime

data class ProgramShow(
	val title: String,
	val description: String?,
	/** null if unknown */
	val start: DateTime?,
	val end: DateTime?,
	/** ready to load, about 900 px wide */
	val imageUrl: String?
) {

	/** @return between 0 and 1, null if the times are unknown */
	fun progressAt(time: DateTime): Float? {
		if (start == null || end == null || !end.isAfter(start)) {
			return null
		}
		val progress = (time.millis - start.millis).toFloat() / (end.millis - start.millis)
		return progress.coerceIn(0f, 1f)
	}

	/** A started minute counts, null if the end is unknown. */
	fun remainingMinutes(time: DateTime): Int? {
		val remainingMillis = (end ?: return null).millis - time.millis
		return ceil(remainingMillis / 60_000.0).toInt().coerceAtLeast(0)
	}
}

/** @param current null in a gap between two shows or if nothing is known */
data class ChannelProgram(val current: ProgramShow?, val next: List<ProgramShow>)

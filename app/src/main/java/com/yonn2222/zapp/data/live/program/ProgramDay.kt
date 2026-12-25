package com.yonn2222.zapp.data.live.program

import androidx.annotation.Keep
import org.joda.time.DateTime

private const val IMAGE_WIDTH = "900"

// The answer of the ARD programme API, only the fields we need

@Keep
data class ApiDay(val channels: List<ApiChannel?>?)

@Keep
data class ApiChannel(val id: String?, val timeSlots: List<List<ApiSlot?>?>?)

@Keep
data class ApiSlot(
	val coreTitle: String?,
	val title: String?,
	val synopsis: String?,
	val broadcastedOn: String?,
	val broadcastEnd: String?,
	val channel: ApiSlotChannel?,
	val images: ApiImages?
)

/** The id differs from the channel for regional windows, for example "ndrhh" within "ndr". */
@Keep
data class ApiSlotChannel(val id: String?)

@Keep
data class ApiImages(val aspect16x9: ApiImage?)

@Keep
data class ApiImage(val src: String?)

// The reduced form which is kept in memory and on disk

/** @param channels shows by the channel id of the ARD */
@Keep
data class StoredDay(val loadedAt: Long, val channels: Map<String, List<StoredShow>>?)

@Keep
data class StoredShow(
	val channelId: String?,
	val title: String?,
	val description: String?,
	val start: Long,
	val end: Long,
	val imageUrl: String?
)

fun ApiDay.toStoredDay(loadedAt: Long): StoredDay {
	val showsByChannel = channels.orEmpty()
		.filterNotNull()
		.filter { it.id != null }
		.associate { channel ->
			val slots = channel.timeSlots.orEmpty().flatMap { it.orEmpty() }
			channel.id!! to slots.mapNotNull { it?.toStoredShow() }
		}

	return StoredDay(loadedAt, showsByChannel)
}

/** @return null if the title or one of the times is missing */
private fun ApiSlot.toStoredShow(): StoredShow? {
	val name = coreTitle?.takeIf { it.isNotBlank() } ?: title ?: return null
	val start = parseMillis(broadcastedOn) ?: return null
	val end = parseMillis(broadcastEnd) ?: return null
	val imageUrl = images?.aspect16x9?.src?.replace("{width}", IMAGE_WIDTH)

	return StoredShow(channel?.id, name, synopsis, start, end, httpsOrNull(imageUrl))
}

fun parseMillis(text: String?): Long? {
	return try {
		text?.let { DateTime.parse(it).millis }
	} catch (e: IllegalArgumentException) {
		null
	}
}

fun httpsOrNull(url: String?): String? {
	return url?.takeIf { it.startsWith("https://") }
}

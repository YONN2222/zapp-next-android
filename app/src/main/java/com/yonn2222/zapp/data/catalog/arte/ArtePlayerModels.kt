package com.yonn2222.zapp.data.catalog.arte

import androidx.annotation.Keep

/** Answer of the player config endpoint. */
@Keep
data class ArtePlayerConfig(val data: ArtePlayerData?)

@Keep
data class ArtePlayerData(val attributes: ArtePlayerAttributes?)

@Keep
data class ArtePlayerAttributes(
	val metadata: ArtePlayerMetadata?,
	val rights: ArtePlayerRights?,
	val restriction: ArtePlayerRestriction?,
	val streams: List<ArtePlayerStream>?
)

@Keep
data class ArtePlayerMetadata(
	val title: String?,
	val subtitle: String?,
	val description: String?,
	val images: List<ArteImage>?,
	val duration: ArtePlayerDuration?,
	val link: ArtePlayerLink?
)

@Keep
data class ArtePlayerDuration(val seconds: Int?)

@Keep
data class ArtePlayerLink(val url: String?)

@Keep
data class ArtePlayerRights(val begin: String?)

/** @param timeSlot daily time in which a video with age rating can be played */
@Keep
data class ArtePlayerRestriction(
	val geoblocking: ArtePlayerGeoblocking?,
	val timeSlot: ArtePlayerTimeSlot?
)

@Keep
data class ArtePlayerGeoblocking(val restrictedArea: Boolean?, val userCountryCode: String?)

@Keep
data class ArtePlayerTimeSlot(val startDate: String?, val endDate: String?)

/** @param slot order of the streams, the first one is the main version */
@Keep
data class ArtePlayerStream(
	val url: String?,
	val slot: Int?,
	val versions: List<ArtePlayerVersion>?
)

@Keep
data class ArtePlayerVersion(
	val audioLanguage: String?,
	val subtitleLanguage: String?,
	val audioDescription: Boolean?
)

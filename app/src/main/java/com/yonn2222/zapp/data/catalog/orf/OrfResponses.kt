package com.yonn2222.zapp.data.catalog.orf

import androidx.annotation.Keep
import com.google.gson.annotations.SerializedName

/* Parts of the page data of ORF. Gson ignores Kotlin's null checks, so everything is nullable. */

@Keep
data class OrfLane(val id: String?, val title: String?, val type: String?)

@Keep
data class OrfList(val headline: String?, val items: List<OrfEntry>?)

/** A video or a series, which ORF calls profile. Each of them only fills a part of the fields. */
@Keep
data class OrfEntry(
	val id: String?,
	val title: String?,
	val description: String?,
	val image: OrfImages?,

	// only for videos
	@SerializedName("video_type") val videoType: String?,
	@SerializedName("profile_title") val seriesTitle: String?,
	@SerializedName("duration_seconds") val durationSeconds: Int?,
	val date: String?,
	@SerializedName("killdate") val availableUntil: String?,
	@SerializedName("right") val allowedCountry: String?,
	@SerializedName("is_drm_protected") val isDrmProtected: Boolean?,
	@SerializedName("is_oegs") val isSignLanguage: Boolean?,
	@SerializedName("has_active_youth_protection") val isAgeBlocked: Boolean?,
	@SerializedName("youth_protection_type") val ageBlockType: String?,
	@SerializedName("share_body") val websiteUrl: String?,
	val sources: OrfSources?,

	// only for series
	@SerializedName("online_episode_count") val episodeCount: Int?,
	@SerializedName("newest_episode_id") val newestEpisodeId: String?,
	@SerializedName("oegs") val isSignLanguageSeries: Boolean?
)

@Keep
data class OrfImages(
	@SerializedName("image16x9_with_logo") val landscape: OrfImage?,
	@SerializedName("image2x3_with_logo") val portrait: OrfImage?
)

@Keep
data class OrfImage(val player: OrfImageFile?)

@Keep
data class OrfImageFile(val url: String?)

@Keep
data class OrfSources(val hls: List<OrfStream>?)

@Keep
data class OrfStream(
	@SerializedName("quality_key") val quality: String?,
	val src: String?,
	@SerializedName("is_drm_protected") val isDrmProtected: Boolean?
)

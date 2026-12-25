package com.yonn2222.zapp.data.catalog.phoenix

import androidx.annotation.Keep
import com.google.gson.JsonElement
import com.google.gson.annotations.SerializedName

/* Parts of the phoenix answers. Gson ignores Kotlin's null checks, so everything is nullable. */

/** A show, the list of all shows or search results. */
@Keep
data class PhoenixPage(val meta: PhoenixMeta?, val content: PhoenixContent?)

@Keep
data class PhoenixMeta(val description: String?)

/** @param nextPage path of the following, older items, empty at the end */
@Keep
data class PhoenixContent(
	val items: List<PhoenixTeaser>?,
	@SerializedName("next_url", alternate = ["next"]) val nextPage: String?
)

/** A link to a show or to an article, which may have a video. */
@Keep
data class PhoenixTeaser(
	val link: String?,
	@SerializedName("titel") val title: String?,
	@SerializedName("subtitel") val subtitle: String?,
	@SerializedName("vorspann") val introduction: String?,

	/** Looks like "2025-08-21 11:15:00", in German time. */
	@SerializedName("online") val publishedAt: String?,
	@SerializedName("bild_ml") val imagePath: String?,
	@SerializedName("inhalt_video") val hasVideo: Boolean?,
	@SerializedName("typ") val type: String?
)

@Keep
data class PhoenixArticle(@SerializedName("absaetze") val paragraphs: List<PhoenixParagraph>?)

/** @param content id of the video, or a text or a list in other paragraphs */
@Keep
data class PhoenixParagraph(
	@SerializedName("typ") val type: String?,
	val subtype: String?,
	val content: JsonElement?
)

@Keep
data class PhoenixVideo(
	val title: String?,
	val leadParagraph: String?,
	val editorialDate: String?,
	@SerializedName("http://zdf.de/rels/sharing-url") val websiteUrl: String?,
	@SerializedName("http://zdf.de/rels/brand") val brand: PhoenixBrand?,
	val mainVideoContent: PhoenixVideoContent?
)

@Keep
data class PhoenixBrand(val title: String?)

@Keep
data class PhoenixVideoContent(@SerializedName("http://zdf.de/rels/target") val target: PhoenixVideoTarget?)

@Keep
data class PhoenixVideoTarget(@SerializedName("http://zdf.de/rels/streams/ptmd-template") val ptmdTemplate: String?)

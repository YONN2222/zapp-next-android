package com.yonn2222.zapp.data.backup

import com.google.gson.JsonObject
import com.google.gson.JsonPrimitive
import com.yonn2222.zapp.data.search.SearchFilter
import com.yonn2222.zapp.data.settings.AppSettings
import com.yonn2222.zapp.data.settings.EntryOrder
import com.yonn2222.zapp.data.settings.LIVE_NOW
import com.yonn2222.zapp.data.settings.RECENT_SEARCHES
import com.yonn2222.zapp.data.settings.SKIP_LENGTHS
import com.yonn2222.zapp.data.settings.Setting
import com.yonn2222.zapp.data.settings.StreamQualityBucket

/** Longer than any video, more would not fit into a number of seconds. */
const val MOST_MINUTES = 7 * 24 * 60

// entries of an order that have another name in the iOS app
private val pageNames = mapOf("my_list" to "myList")
private val rowNames = mapOf(LIVE_NOW to "live")
private val sectionNames = mapOf(RECENT_SEARCHES to "recent")

private val qualityNames = mapOf(
	StreamQualityBucket.LOWEST to "Low",
	StreamQualityBucket.MEDIUM to "Medium",
	StreamQualityBucket.HIGHEST to "High"
)

/** @param read must not change a setting the user has already changed on this device */
private class BackupSetting(val write: (JsonObject) -> Unit, val read: (JsonObject) -> Unit)

/** Settings of the device in a backup, with the names and values of the iOS app. */
fun AppSettings.deviceToJson(): JsonObject = toJson(deviceSettings())

fun AppSettings.addMissingToDevice(json: JsonObject) = deviceSettings().forEach { it.read(json) }

/** The same for those of the profile. */
fun AppSettings.profileToJson(): JsonObject = toJson(profileSettings())

fun AppSettings.addMissingToProfile(json: JsonObject) = profileSettings().forEach { it.read(json) }

private fun toJson(settings: List<BackupSetting>) = JsonObject().also { json -> settings.forEach { it.write(json) } }

private fun AppSettings.deviceSettings() = listOf(
	order("general_bottomBar", bottomBar, pageNames),
	choice("appearance_cardSize", cardSize),
	switch("appearance_cardTitles", showsCardTitles),
	choice("appearance_glass", glassLook),
	switch("downloadOverWifiOnly", downloadsOnlyOnWifi),
	switch("profiles_askAtStart", asksForProfile),
	single("streamQualityWifi", wifiQuality, ::toQualityName, ::toQuality),
	mobileData(mobileQuality)
)

private fun AppSettings.profileSettings() = listOf(
	switch("classicMode", classicMode),
	choice("general_startPage", startPage),
	order("sources_order", broadcasters),
	keySet("sources_channelsOff", channelsOff),
	order("home_rows", homeRows, rowNames),
	switch("home_hero", showsHero),
	switch("home_heroAuto", changesHero),
	order("live_channels", channels),
	choice("live_view", liveView),
	choice("live_filter", firstLiveFilter),
	keySet("live_favorites", favoriteChannels),
	keySet("live_regions", liveRegions),
	choice("search_order", searchOrder),
	order("search_sections", searchSections, sectionNames),
	filter("search", "sources", searchFilter),
	switch("search_remember", remembersSearches),
	choice("classic_rows", classicLook),
	classicFacts(this),
	choice("classic_order", classicOrder),
	filter("classic", "channels", classicFilter),
	choice("classic_tap", classicTap),
	switch("history_remember", remembersHistory),
	single("player_skip", skipSeconds, ::JsonPrimitive) { value ->
		value.takeIf { it.isNumber }?.asDouble?.toInt()?.takeIf { it in SKIP_LENGTHS }
	},
	switch("player_autoNext", playsNextEpisode),
	choice("player_audio", audio),
	choice("player_subtitles", subtitles),
	// only this app has them
	switch("player_locksLandscape", locksLandscape),
	switch("player_pictureInPictureOnBack", pictureInPictureOnBack),
	switch("player_zoom", zoomsVideo)
)

private fun <T> single(
	key: String,
	setting: Setting<T>,
	toJson: (T) -> JsonPrimitive?,
	fromJson: (JsonPrimitive) -> T?
) = BackupSetting(
	write = { json -> if (setting.isStored) toJson(setting.value.value)?.let { json.add(key, it) } },
	read = { json ->
		val value = json[key] as? JsonPrimitive
		if (value != null && !setting.isStored) fromJson(value)?.let(setting::set)
	}
)

private fun switch(key: String, setting: Setting<Boolean>) =
	single(key, setting, ::JsonPrimitive) { value -> value.takeIf { it.isBoolean }?.asBoolean }

private fun <T : Enum<T>> choice(key: String, setting: Setting<T>) = single(
	key, setting,
	toJson = { JsonPrimitive(iosName(it)) },
	fromJson = { value -> setting.value.value.declaringJavaClass.enumConstants!!.find { iosName(it) == value.asString } }
)

/** One key per line. */
private fun keySet(key: String, setting: Setting<Set<String>>) = single(
	key, setting,
	toJson = { JsonPrimitive(it.sorted().joinToString("\n")) },
	fromJson = { linesOf(it).toSet() }
)

/**
 * One entry per line, with a minus if it is hidden and a plus if not.
 *
 * @param names of entries that are different in the iOS app
 */
private fun order(key: String, setting: Setting<EntryOrder>, names: Map<String, String> = emptyMap()) = single(
	key, setting,
	toJson = { order ->
		val lines = (order.keys + (order.hiddenKeys - order.keys.toSet())).map { entry ->
			(if (entry in order.hiddenKeys) "-" else "+") + (names[entry] ?: toIosRowKey(entry))
		}
		JsonPrimitive(lines.joinToString("\n"))
	},
	fromJson = { value ->
		fun ownName(line: String): String {
			val name = line.drop(1)
			return names.entries.find { it.value == name }?.key ?: toOwnRowKey(name)
		}

		val lines = linesOf(value)
		EntryOrder(lines.map(::ownName), lines.filter { it.startsWith("-") }.map(::ownName).toSet())
	}
)

/** The iOS app has three settings for it. */
private fun filter(page: String, sourcesName: String, setting: Setting<SearchFilter>): BackupSetting {
	val sourcesKey = "${page}_$sourcesName"
	val minKey = "${page}_minMinutes"
	val maxKey = "${page}_maxMinutes"
	val subtitlesKey = "${page}_onlyWithSubtitles"

	return BackupSetting(
		write = { json ->
			val filter = setting.value.value
			if (filter.broadcasters.isNotEmpty()) json.addProperty(sourcesKey, filter.broadcasters.sorted().joinToString("\n"))
			filter.minMinutes?.let { json.addProperty(minKey, it) }
			filter.maxMinutes?.let { json.addProperty(maxKey, it) }
			if (filter.onlyWithSubtitles) json.addProperty(subtitlesKey, true)
		},
		read = { json ->
			val filter = SearchFilter(
				broadcasters = (json[sourcesKey] as? JsonPrimitive)?.let(::linesOf).orEmpty().toSet(),
				minMinutes = toMinutes(json[minKey] as? JsonPrimitive),
				maxMinutes = toMinutes(json[maxKey] as? JsonPrimitive),
				onlyWithSubtitles = json[subtitlesKey] == JsonPrimitive(true)
			)
			if (filter != SearchFilter() && !setting.isStored) setting.set(filter)
		}
	)
}

/** The iOS app asks separately whether mobile data may be used and with which quality. */
private fun mobileData(setting: Setting<StreamQualityBucket?>) = BackupSetting(
	write = { json ->
		val quality = setting.value.value
		if (quality != null) {
			json.addProperty("mobileDataUse", if (quality == StreamQualityBucket.DISABLED) "wifiOnly" else "always")
			toQualityName(quality)?.let { json.add("streamQualityCellular", it) }
		}
	},
	read = { json ->
		val use = (json["mobileDataUse"] as? JsonPrimitive)?.asString
		val quality = (json["streamQualityCellular"] as? JsonPrimitive)?.let(::toQuality)
		if (!setting.isStored && use == "wifiOnly") setting.set(StreamQualityBucket.DISABLED)
		if (!setting.isStored && use == "always") setting.set(quality ?: StreamQualityBucket.MEDIUM)
	}
)

private fun classicFacts(settings: AppSettings): BackupSetting {
	val facts = settings.classicFacts

	return BackupSetting(
		write = { json ->
			val hidden = facts.filterValues { !it.value.value }.keys.map(::iosName)
			if (facts.values.any { it.isStored }) json.addProperty("classic_hiddenFacts", hidden.sorted().joinToString("\n"))
		},
		read = { json ->
			val hidden = (json["classic_hiddenFacts"] as? JsonPrimitive)?.let(::linesOf)
			if (hidden != null && facts.values.none { it.isStored }) {
				facts.forEach { (fact, setting) -> setting.set(iosName(fact) !in hidden) }
			}
		}
	)
}

/** @return null for no limit */
fun toMinutes(value: JsonPrimitive?): Int? =
	value?.takeIf { it.isNumber }?.asDouble?.coerceIn(0.0, MOST_MINUTES.toDouble())?.toInt()?.takeIf { it > 0 }

/** "myList" for MyList. */
private fun iosName(choice: Enum<*>) = choice.name.replaceFirstChar { it.lowercase() }

private fun linesOf(value: JsonPrimitive): List<String> = value.asString.split("\n").filter { it.isNotEmpty() }

private fun toQualityName(quality: StreamQualityBucket): JsonPrimitive? = qualityNames[quality]?.let(::JsonPrimitive)

private fun toQuality(value: JsonPrimitive) = qualityNames.entries.find { it.value == value.asString }?.key

package com.yonn2222.zapp.data.settings

import android.content.Context
import androidx.core.content.edit
import androidx.preference.PreferenceManager
import com.google.gson.reflect.TypeToken
import com.yonn2222.zapp.data.catalog.ChannelFilter
import com.yonn2222.zapp.data.catalog.ChannelTable
import com.yonn2222.zapp.data.catalog.KnownCountry
import com.yonn2222.zapp.data.follow.FollowedSeries
import com.yonn2222.zapp.data.personal.ExpiryNotice
import com.yonn2222.zapp.data.profiles.ActiveProfile
import com.yonn2222.zapp.data.reminders.Reminder
import com.yonn2222.zapp.data.search.OwnRow
import com.yonn2222.zapp.data.search.SearchFilter
import com.yonn2222.zapp.data.search.SearchOrder
import com.yonn2222.zapp.data.sync.note

/** Of a profile: noted by the app itself or part of the sync. */
private val KEYS_WITHOUT_A_CHOICE =
	setOf("last_opened_page", "followed_series", "followed_series_changes", "own_rows", "own_rows_changes")

/** Everything the user can change about the app. No other place reads or writes these values. */
class AppSettings(
	private val context: Context,
	private val activeProfile: ActiveProfile,

	/** Null for the active one, which can change. */
	private val profileId: String? = null
) {

	/** A new setting for the device also needs a line in [moveOldSettings]. */
	private val device = SettingsStorage(
		preferences = { PreferenceManager.getDefaultSharedPreferences(context) },
		listPreferences = { listPreferences(context) }
	)
	private val profile = SettingsStorage({ activeProfile.preferencesOf(profileId ?: activeProfile.id.value) })

	init {
		moveClassicStartPage()
	}

	/** A kids profile has the start values, there is no page to change them. */
	val isKids: Boolean
		get() = activeProfile.isKids(profileId ?: activeProfile.id.value)

	// the same for all profiles

	val bottomBar = device.entryOrder("bottom_bar", "bottom_bar_hidden")

	val cardSize = device.choice("card_size", CardSize.Normal)
	val showsCardTitles = device.switch("card_titles", default = true)
	val glassLook = device.choice("glass_look", GlassLook.Normal)

	/** "Wer schaut?" at the start of the app, if there are several profiles. */
	val asksForProfile = device.switch("ask_for_profile", default = true)

	val sendsUsageNumbers = device.switch("usage_numbers", default = false)

	/** How often the app has asked for the usage numbers, the highest value also means answered. */
	val usageQuestions = device.number("usage_questions", default = 0, choices = listOf(0, 1, 2))

	val wifiQuality = device.choice("pref_key_stream_quality_wifi", StreamQualityBucket.HIGHEST)

	/** Null as long as the user has not decided whether videos may use mobile data. */
	val mobileQuality = device.undecidedChoice("pref_key_stream_quality_cellular", StreamQualityBucket.entries)

	val downloadsOnlyOnWifi = device.switch("pref_download_wifi_only", default = true)
	/** What the last notification about expiring videos was about, by profile. They are planned for all at once. */
	val expiryNotices = device.json(
		"expiry_notices", emptyMap<String, ExpiryNotice>(), object : TypeToken<Map<String, ExpiryNotice>>() {}.type
	)
	val knownCountry = device.json("known_country", KnownCountry(), KnownCountry::class.java)

	/** When the app last looked for new episodes, which it does for all profiles at once. */
	val episodesCheckedAt = device.json("episodes_checked_at", 0L, Long::class.javaObjectType)
	val downloadsToSdCard = device.switch("pref_key_download_to_sd_card", default = true)

	// own ones for every profile

	/** Without the home page, only live, search and my list. Off in a kids profile, see [isClassic]. */
	val classicMode = profile.switch("classic_mode", default = false)
	val startPage = profile.choice("start_page", StartPage.Home)
	val lastOpenedPage = profile.choice("last_opened_page", StartPage.Home)

	/** Order of the Mediatheken, the hidden ones are switched off. */
	val broadcasters = profile.entryOrder("broadcasters", "broadcasters_off")

	/** Single channels that are switched off everywhere. */
	val channelsOff = profile.keySet("channels_off")

	val liveView = profile.choice("live_view", LiveView.Cards)
	val firstLiveFilter = profile.choice("first_filter", LiveFilter.All)

	val skipSeconds = profile.number("skip_length", default = 10, SKIP_LENGTHS)
	val playsNextEpisode = profile.switch("next_episode_auto", default = true)
	val audio = profile.choice("preferred_audio", AudioChoice.German)
	val subtitles = profile.choice("preferred_subtitles", SubtitleChoice.Automatic)
	val locksLandscape = profile.switch("pref_detail_landscape", default = true)
	val pictureInPictureOnBack = profile.switch("pref_key_pip_on_back", default = false)
	val zoomsVideo = profile.switch("pref_key_player_zoomed", default = false)

	val homeRows = profile.entryOrder("home_rows", "home_rows_hidden")
	val showsHero = profile.switch("hero_visible", default = true)
	val changesHero = profile.switch("hero_auto", default = true)

	/** The names are older than this class, so the order from older versions is kept. */
	val channels = profile.entryOrder("PREF_KEY_CHANNEL_ORDER", "PREF_KEY_CHANNELS_NOT_VISIBLE")

	val followedSeriesChanges = profile.listChanges("followed_series_changes")
	val followedSeries: Setting<List<FollowedSeries>> = profile.json(
		"followed_series", emptyList(), object : TypeToken<List<FollowedSeries>>() {}.type,
		onChange = { old, new ->
			// the known episodes belong to this device
			followedSeriesChanges.note(
				old.associate { it.item.libraryId to it.item }, new.associate { it.item.libraryId to it.item }
			)
		}
	)

	val favoriteChannels = profile.keySet("favorite_channels")

	/** One chosen channel per broadcaster with regional variants. */
	val liveRegions = profile.keySet("live_regions")

	/** Broadcaster the user chose for a series or film, by its title. */
	val sourceChoices =
		profile.json("source_choices", emptyMap<String, String>(), object : TypeToken<Map<String, String>>() {}.type)

	val reminders = profile.json("reminders", emptyList<Reminder>(), object : TypeToken<List<Reminder>>() {}.type)

	val searchOrder = profile.choice("search_order", SearchOrder.Relevance)
	val searchSections = profile.entryOrder("search_sections", "search_sections_hidden")
	val searchFilter = profile.json("search_filter", SearchFilter(), SearchFilter::class.java)

	/** The name is older than this class. */
	val remembersSearches = profile.switch("pref_key_search_history", default = true)
	val ownRowsChanges = profile.listChanges("own_rows_changes")
	val ownRows: Setting<List<OwnRow>> = profile.json(
		"own_rows", emptyList(), object : TypeToken<List<OwnRow>>() {}.type,
		onChange = { old, new -> ownRowsChanges.note(old.associateBy { it.key }, new.associateBy { it.key }) }
	)

	/** Off: nothing new gets into the history. The progress is still saved. */
	val remembersHistory = profile.switch("history_remember", default = true)

	val classicLook = profile.choice("classic_look", ClassicLook.Normal)
	val classicFacts = ClassicFact.entries.associateWith { fact ->
		profile.switch("classic_fact_${fact.name.lowercase()}", fact.isShownByDefault)
	}
	val classicOrder = profile.choice("classic_order", SearchOrder.Newest)
	val classicFilter = profile.json("classic_filter", SearchFilter(), SearchFilter::class.java)
	val classicTap = profile.choice("classic_tap", ClassicTap.Details)

	/** True as soon as the user has changed something of the profile, also if it is back to normal by now. */
	val isAnythingStored: Boolean
		get() = activeProfile.preferencesOf(profileId ?: activeProfile.id.value).all.keys.any { it !in KEYS_WITHOUT_A_CHOICE }

	/** Those of any profile, for example to remind somebody who is not using the app now. */
	fun of(profileId: String): AppSettings {
		return if (profileId == activeProfile.id.value) this else boundTo(profileId)
	}

	/** Stays with this profile, also when it becomes the active one or stops being it. For longer work. */
	fun boundTo(profileId: String) = AppSettings(context, activeProfile, profileId)

	/** Call this after another profile was chosen, or after its stored values have changed. */
	fun reload() {
		moveClassicStartPage()
		device.reload()
		profile.reload()
	}

	val isClassic: Boolean
		get() = classicMode.value.value && !isKids

	/** The classic mode was a start page before. */
	private fun moveClassicStartPage() {
		val preferences = activeProfile.preferencesOf(profileId ?: activeProfile.id.value)
		if (preferences.getString("start_page", null) != "classic") return

		preferences.edit {
			putBoolean("classic_mode", true)
			remove("start_page")
		}
	}

	fun resetClassicMode() {
		(classicFacts.values + listOf(classicLook, classicOrder, classicFilter, classicTap)).forEach { it.reset() }
	}
}

/** What the profile may see now. Never keep it, everything about it can change. */
fun AppSettings.channelFilter(table: ChannelTable) =
	ChannelFilter(table, broadcasters.value.value, channelsOff.value.value, isKids)

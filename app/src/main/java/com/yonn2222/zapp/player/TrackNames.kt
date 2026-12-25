package com.yonn2222.zapp.player

import android.content.res.Resources
import androidx.media3.common.C
import androidx.media3.common.Format
import com.yonn2222.zapp.R
import java.util.Locale

private val UNKNOWN_LANGUAGES = setOf(C.LANGUAGE_UNDETERMINED, "mis", "mul", "zxx")

/** Names that ARTE gives instead of real ones, for example "VA-ALL", "VOF-STMF" or "VO (Forced)". */
private val ARTE_CODE = "V(O|A|F)[A-Z]*(-[A-Z]+)*( \\(Forced\\))?".toRegex()

private val AUDIO_DESCRIPTION = "audiodeskription|audio description|hörfilm|^V[AF]AUD$".toRegex(RegexOption.IGNORE_CASE)
private val CLEAR_SPEECH = "klare sprache".toRegex(RegexOption.IGNORE_CASE)
private val CLOSED_CAPTIONS = "gehörlos|schwerhörig|hörgeschädigt|-(ST)?MA?[A-Z]?L?$".toRegex(RegexOption.IGNORE_CASE)

/**
 * Names tracks by their language and by what the track says about itself, because the names of the
 * broadcasters are often unclear ("TV Ton", "VA-ALL").
 *
 * @param fallback name if nothing at all is known
 * @return names in the order of [formats], only the same track in another quality has the same name
 */
fun trackNames(formats: List<Format>, resources: Resources, locale: Locale, fallback: (Format) -> String): List<String> {
	val languages = formats.map { it.baseName(resources, locale) ?: fallback(it) }
	val kinds = formats.map { it.kindNames(resources) }

	return formats.mapIndexed { index, format ->
		val alike = formats.filterIndexed { other, _ -> languages[other] == languages[index] && kinds[other] == kinds[index] }
		val details = kinds[index] + listOfNotNull(format.differenceTo(alike, languages[index], kinds[index]))

		if (details.isEmpty()) languages[index] else "${languages[index]} (${details.joinToString()})"
	}
}

val Format.describesVideo: Boolean
	get() = roleFlags and C.ROLE_FLAG_DESCRIBES_VIDEO != 0 || AUDIO_DESCRIPTION.containsMatchIn(label.orEmpty())

/** Lines for foreign passages, the player shows them without being asked. */
val Format.isForced: Boolean
	get() = selectionFlags and C.SELECTION_FLAG_FORCED != 0

private fun Format.baseName(resources: Resources, locale: Locale): String? {
	val name = label ?: return languageName(language, locale)
	val isCode = ARTE_CODE.matches(name)

	return languageName(language, locale) ?: when {
		isCode && name.startsWith("VA") -> languageName("de", locale)
		isCode && name.startsWith("VF") -> languageName("fr", locale)
		isCode -> resources.getString(R.string.player_version_original)
		else -> name.substringBefore(" (")
	}
}

private fun languageName(language: String?, locale: Locale): String? {
	val code = language?.takeIf { it !in UNKNOWN_LANGUAGES } ?: return null
	val name = Locale.forLanguageTag(code).getDisplayLanguage(locale)

	// languages without a name come back as their code
	return name.takeIf { it.isNotEmpty() && it != code }?.replaceFirstChar { it.uppercase(locale) }
}

private fun Format.kindNames(resources: Resources): List<String> {
	val name = label.orEmpty()
	val isForHearingImpaired = roleFlags and C.ROLE_FLAG_DESCRIBES_MUSIC_AND_SOUND != 0 || CLOSED_CAPTIONS.containsMatchIn(name)

	return listOfNotNull(
		R.string.player_version_audio_description.takeIf { describesVideo },
		R.string.player_version_clear_speech.takeIf { CLEAR_SPEECH.containsMatchIn(name) },
		R.string.player_version_closed_captions.takeIf { isForHearingImpaired }
	).map(resources::getString)
}

/** @return null if there is only one of these or if all are the same */
private fun Format.differenceTo(alike: List<Format>, language: String, kinds: List<String>): String? {
	if (alike.distinctBy { it.channelCount }.size > 1) {
		return when (channelCount) {
			1 -> "Mono"
			2 -> "Stereo"
			6 -> "5.1"
			8 -> "7.1"
			else -> null
		}
	}

	val labels = alike.map { it.label }.distinct()
	if (labels.size < 2) return null

	val name = label
	val saysMore = name != null && name != language && name !in kinds && "(" !in name && !ARTE_CODE.matches(name)
	val position = labels.indexOf(name) + 1
	return if (saysMore) name else position.toString().takeIf { position > 1 }
}

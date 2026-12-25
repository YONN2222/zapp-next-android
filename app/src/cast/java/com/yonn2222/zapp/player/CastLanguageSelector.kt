package com.yonn2222.zapp.player

import androidx.media3.cast.CastTrackSelector
import androidx.media3.common.C
import androidx.media3.common.TrackGroup
import androidx.media3.common.TrackSelectionParameters
import com.google.common.collect.ImmutableSet

/** Applies the languages of [PlayerLanguages] on the television, Media3 has nothing for this. */
class CastLanguageSelector : CastTrackSelector() {

	override fun evaluate(request: CastTrackSelectorRequest): CastTrackSelectorResult {
		val chosen = chooseTracks(
			request.trackGroupList, request.currentlySelectedTrackGroups, request.trackSelectionParameters
		)
		return request.buildResultUpon().setSelections(ImmutableSet.copyOf(chosen)).build()
	}
}

/** @return at most one audio track and one for subtitles, together with everything that is neither */
fun chooseTracks(
	all: List<TrackGroup>,
	selected: Set<TrackGroup>,
	parameters: TrackSelectionParameters
): Set<TrackGroup> {
	val audio = all.filter { it.type == C.TRACK_TYPE_AUDIO }
	val texts = all.filter { it.type == C.TRACK_TYPE_TEXT }
	val others = selected.filter { it !in audio && it !in texts }

	val chosenAudio = audio.find { it in parameters.overrides }
		?: audio.findLanguage(parameters.preferredAudioLanguages)
		?: audio.find { it in selected }
	val chosenText = (texts.find { it in parameters.overrides } ?: texts.findLanguage(parameters.preferredTextLanguages))
		.takeIf { C.TRACK_TYPE_TEXT !in parameters.disabledTrackTypes }

	return (others + listOfNotNull(chosenAudio, chosenText)).toSet()
}

private fun List<TrackGroup>.findLanguage(languages: List<String>): TrackGroup? {
	return languages.firstNotNullOfOrNull { language -> find { it.getFormat(0).language?.substringBefore('-') == language } }
}

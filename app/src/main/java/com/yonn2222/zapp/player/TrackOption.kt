package com.yonn2222.zapp.player

import android.content.res.Resources
import androidx.media3.common.C
import androidx.media3.common.MimeTypes
import androidx.media3.common.Player
import androidx.media3.common.TrackSelectionOverride
import androidx.media3.common.Tracks
import androidx.media3.ui.DefaultTrackNameProvider
import java.util.Locale

/**
 * Audio or subtitle language the user can choose.
 */
class TrackOption(
	val label: String,
	val isSelected: Boolean,
	val select: () -> Unit
)

/**
 * @param trackType [C.TRACK_TYPE_AUDIO] or [C.TRACK_TYPE_TEXT]
 * @return all tracks that are part of the current video or have been added to it
 */
fun Player.getTrackOptions(trackType: @C.TrackType Int, resources: Resources): List<TrackOption> {
	val trackNameProvider = DefaultTrackNameProvider(resources)

	val groups = currentTracks.groups
		.filter { it.type == trackType && it.isSupported }
		// placeholder for captions inside of the video stream, almost always empty
		.filter { it.getTrackFormat(0).sampleMimeType != MimeTypes.APPLICATION_CEA608 }

	val shownGroups = groups.filterNot { group -> isPartOfAnother(group, groups) }

	// tracks of the same group only differ in quality
	val formats = shownGroups.map { it.getTrackFormat(0) }
	val names = trackNames(formats, resources, Locale.getDefault(), trackNameProvider::getTrackName)

	return shownGroups.zip(names)
		.groupBy({ (_, name) -> name }, { (group, _) -> group })
		.map { (name, same) -> TrackOption(name, same.any { it.isSelected }) { select(same.first()) } }
}

/** The complete subtitles of a language also contain its lines for foreign passages. */
private fun isPartOfAnother(group: Tracks.Group, groups: List<Tracks.Group>): Boolean {
	val format = group.getTrackFormat(0)
	return format.isForced && groups.any {
		val other = it.getTrackFormat(0)
		!other.isForced && other.language == format.language
	}
}

/** Selects the first language that is not German, together with German subtitles. */
fun Player.selectOriginalAudio() {
	val original = currentTracks.groups.find { group ->
		val format = group.getTrackFormat(0)

		group.type == C.TRACK_TYPE_AUDIO && group.isSupported && !format.describesVideo &&
			format.language != null && format.language != "de"
	} ?: return

	select(original)
	trackSelectionParameters = trackSelectionParameters.buildUpon()
		.setPreferredTextLanguage(VideoInfo.LANGUAGE_GERMAN)
		.build()
}

private fun Player.select(group: Tracks.Group) {
	val allTracks = (0 until group.length).toList()

	trackSelectionParameters = trackSelectionParameters
		.buildUpon()
		.setTrackTypeDisabled(group.type, false)
		.setOverrideForType(TrackSelectionOverride(group.mediaTrackGroup, allTracks))
		.apply {
			// the override is lost when another version of the video gets loaded
			if (group.type == C.TRACK_TYPE_TEXT) {
				setPreferredTextLanguage(group.getTrackFormat(0).language)
			}
		}
		.build()
}

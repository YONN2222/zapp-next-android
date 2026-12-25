package com.yonn2222.zapp.player

import android.content.Context
import androidx.media3.common.C
import androidx.media3.common.Player
import androidx.media3.common.TrackSelectionParameters
import androidx.media3.common.Tracks
import com.yonn2222.zapp.R
import com.yonn2222.zapp.data.settings.AppSettings
import com.yonn2222.zapp.data.settings.AudioChoice
import com.yonn2222.zapp.data.settings.SubtitleChoice
import com.yonn2222.zapp.player.versions.VideoVersion
import com.yonn2222.zapp.player.versions.VideoVersionRepository
import com.yonn2222.zapp.player.versions.VideoVersions
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

data class LanguageOptions(
	val audio: List<TrackOption> = emptyList(),
	val subtitles: List<TrackOption> = emptyList(),
	val isLoading: Boolean = false
) {
	val hasChoice: Boolean
		get() = audio.size > 1 || subtitles.isNotEmpty()
}

/**
 * Audio languages and subtitles of the current video. They are part of the stream or, at some
 * broadcasters, versions with their own files.
 *
 * @param playVersion has to load the files of another version
 */
class PlayerLanguages(
	private val context: Context,
	private val output: StateFlow<Player>,
	private val settings: AppSettings,
	private val versionRepository: VideoVersionRepository,
	private val chosen: ChosenLanguages,
	private val scope: CoroutineScope,
	private val playVersion: (VideoVersion) -> Unit
) : Player.Listener {

	private val player get() = output.value

	private val _options = MutableStateFlow(LanguageOptions())
	val options: StateFlow<LanguageOptions> = _options

	private var versions = emptyList<VideoVersion>()
	private var currentUrl: String? = null
	private var loadVersionsJob: Job? = null

	/** The language of the original is only known when its tracks are there. */
	private var isLookingForOriginal = false

	/** Chosen before, but their tracks or versions are not loaded yet. */
	private var missingAudio: String? = null
	private var missingSubtitles: String? = null

	init {
		scope.launch { output.listen(this@PlayerLanguages) }
	}

	/** Call this before another video starts. */
	fun reset(video: VideoInfo) {
		versions = emptyList()
		currentUrl = null
		chosen.startVideo(video)
		missingAudio = chosen.audio
		missingSubtitles = chosen.subtitles
		isLookingForOriginal = prefersOriginal()
		applyPreferences()

		loadVersionsJob?.cancel()
		loadVersionsJob = scope.launch {
			_options.value = LanguageOptions(isLoading = true)
			val found = versionRepository.getVersions(video)
			_options.value = LanguageOptions(isLoading = false)
			found?.let(::useVersions)
			updateOptions()
		}
	}

	override fun onTracksChanged(tracks: Tracks) {
		if (isLookingForOriginal && tracks.containsType(C.TRACK_TYPE_AUDIO)) {
			isLookingForOriginal = false
			player.selectOriginalAudio()
		}
		updateOptions()
	}

	override fun onTrackSelectionParametersChanged(parameters: TrackSelectionParameters) = updateOptions()

	private fun useVersions(found: VideoVersions) {
		versions = found.selectable
		val original = versions.find { it.isOriginal }.takeIf { prefersOriginal() }

		if (original != null) {
			switchTo(original.copy(subtitleLanguage = VideoInfo.LANGUAGE_GERMAN))
		} else {
			// loads the video again only if there is a new url or additional subtitles
			found.current?.let(::switchTo)
		}
	}

	private fun prefersOriginal() = chosen.audio == null && settings.audio.value.value == AudioChoice.Original

	private fun switchTo(version: VideoVersion) {
		currentUrl = version.url

		player.trackSelectionParameters = player.trackSelectionParameters.buildUpon()
			.apply {
				version.audioLanguage?.let { setPreferredAudioLanguage(it) }
				version.subtitleLanguage?.let { setPreferredTextLanguage(it) }
			}
			.build()

		playVersion(version)
		updateOptions()
	}

	private fun applyPreferences() {
		val subtitles = settings.subtitles.value.value
		val parameters = player.trackSelectionParameters.buildUpon()
			.clearOverrides()
			.setTrackTypeDisabled(C.TRACK_TYPE_TEXT, subtitles == SubtitleChoice.Never)
			.setPreferredAudioLanguage(VideoInfo.LANGUAGE_GERMAN)
			.setPreferredTextLanguage(if (subtitles == SubtitleChoice.Always) VideoInfo.LANGUAGE_GERMAN else null)

		if (subtitles == SubtitleChoice.Automatic) {
			parameters.setPreferredTextLanguageAndRoleFlagsToCaptioningManagerSettings()
		}
		player.trackSelectionParameters = parameters.build()
	}

	private fun updateOptions() {
		val audio = audioOptions().map { option ->
			TrackOption(option.label, option.isSelected) {
				chosen.audio = option.label
				missingAudio = null
				option.select()
			}
		}
		val subtitles = subtitleOptions().map { option ->
			TrackOption(option.label, option.isSelected) {
				chosen.subtitles = option.label
				missingSubtitles = null
				option.select()
			}
		}
		_options.value = LanguageOptions(audio, subtitles, _options.value.isLoading)

		audio.find { it.label == missingAudio }?.select()
		subtitles.find { it.label == missingSubtitles }?.select()
	}

	private fun audioOptions(): List<TrackOption> {
		val tracks = player.getTrackOptions(C.TRACK_TYPE_AUDIO, context.resources)

		// a single version offers no choice
		if (versions.size < 2) {
			return tracks
		}

		val versionOptions = versions.map { version ->
			TrackOption(version.label, version.url == currentUrl) { switchTo(version) }
		}

		if (tracks.size < 2) return versionOptions

		// the languages inside of the current version replace its own entry
		return tracks + versionOptions.filterNot { version ->
			version.isSelected || tracks.any { it.label == version.label || it.label.endsWith("(${version.label})") }
		}
	}

	private fun subtitleOptions(): List<TrackOption> {
		val subtitles = player.getTrackOptions(C.TRACK_TYPE_TEXT, context.resources)

		if (subtitles.isEmpty()) {
			return emptyList()
		}

		val noSubtitles = TrackOption(
			label = context.getString(R.string.player_languages_subtitles_off),
			isSelected = subtitles.none { it.isSelected }
		) {
			player.trackSelectionParameters = player.trackSelectionParameters.buildUpon()
				.setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true)
				.build()
		}

		return listOf(noSubtitles) + subtitles
	}
}

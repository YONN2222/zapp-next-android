package com.yonn2222.zapp.ui.settings

import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import com.yonn2222.zapp.R
import com.yonn2222.zapp.data.settings.AppSettings
import com.yonn2222.zapp.data.settings.AudioChoice
import com.yonn2222.zapp.data.settings.SKIP_LENGTHS
import com.yonn2222.zapp.data.settings.StreamQualityBucket
import com.yonn2222.zapp.data.settings.SubtitleChoice
import org.koin.compose.koinInject

private val wifiQualities = StreamQualityBucket.entries - StreamQualityBucket.DISABLED

/** Null means that the player asks. */
private val mobileQualities = listOf(null) + StreamQualityBucket.entries

@Composable
fun PlaybackSettingsScreen(onBackClick: () -> Unit, settings: AppSettings = koinInject()) {
	val pageSettings = with(settings) {
		listOf(
			skipSeconds, playsNextEpisode, audio, subtitles, wifiQuality, mobileQuality, locksLandscape, pictureInPictureOnBack
		)
	}

	ResettablePage(R.string.playback, onBackClick, onReset = { pageSettings.forEach { it.reset() } }) {
		item {
			ChoiceRow(stringResource(R.string.skip_length), settings.skipSeconds, SKIP_LENGTHS) {
				pluralStringResource(R.plurals.seconds, it, it)
			}
			SwitchRow(stringResource(R.string.next_episode_auto), settings.playsNextEpisode)
			ChoiceRow(stringResource(R.string.preferred_audio), settings.audio, AudioChoice.entries) { choice ->
				stringResource(if (choice == AudioChoice.German) R.string.audio_german else R.string.audio_original)
			}
			ChoiceRow(stringResource(R.string.preferred_subtitles), settings.subtitles, SubtitleChoice.entries) { choice ->
				stringResource(
					when (choice) {
						SubtitleChoice.Automatic -> R.string.subtitles_automatic
						SubtitleChoice.Always -> R.string.subtitles_always
						SubtitleChoice.Never -> R.string.subtitles_never
					}
				)
			}
			SwitchRow(stringResource(R.string.locks_landscape), settings.locksLandscape)
			SwitchRow(
				stringResource(R.string.pip_on_back),
				settings.pictureInPictureOnBack,
				stringResource(R.string.pip_on_back_summary)
			)

			SettingsHeading(stringResource(R.string.picture_quality))
			ChoiceRow(stringResource(R.string.quality_wifi), settings.wifiQuality, wifiQualities) {
				stringResource(qualityText(it))
			}
			ChoiceRow(stringResource(R.string.quality_mobile), settings.mobileQuality, mobileQualities) {
				stringResource(qualityText(it))
			}
		}
	}
}

@StringRes
private fun qualityText(quality: StreamQualityBucket?): Int = when (quality) {
	null -> R.string.quality_ask
	StreamQualityBucket.DISABLED -> R.string.mobile_data_wifi_only
	StreamQualityBucket.LOWEST -> R.string.quality_low
	StreamQualityBucket.MEDIUM -> R.string.quality_medium
	StreamQualityBucket.HIGHEST -> R.string.quality_high
}

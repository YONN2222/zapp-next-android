package com.yonn2222.zapp.download

import androidx.media3.common.C
import androidx.media3.common.Format
import androidx.media3.common.StreamKey
import androidx.media3.exoplayer.hls.playlist.HlsMultivariantPlaylist
import androidx.media3.exoplayer.hls.playlist.HlsMultivariantPlaylist.Rendition
import androidx.media3.exoplayer.hls.playlist.HlsMultivariantPlaylist.Variant
import com.yonn2222.zapp.data.library.Quality
import com.yonn2222.zapp.player.describesVideo

private const val GERMAN = "de"

/** Largest height of the picture, the next lower one is taken if a stream does not have it. */
private val Quality.maxHeight: Int
	get() = when (this) {
		Quality.Low -> 480
		Quality.Medium -> 720
		Quality.High -> 1080
	}

/**
 * Chooses what is stored of a stream: one picture, one audio language and all subtitles, because
 * those are tiny.
 */
fun chooseStreamKeys(
	playlist: HlsMultivariantPlaylist,
	quality: Quality,
	wantsOriginalAudio: Boolean
): List<StreamKey> {
	val variant = chooseVariant(playlist.variants, quality)
	val audio = chooseAudio(playlist.audios.filter { it.groupId == variant.audioGroupId }, wantsOriginalAudio)
	val subtitles = playlist.subtitles.filter { it.groupId == variant.subtitleGroupId }

	return listOf(StreamKey(HlsMultivariantPlaylist.GROUP_INDEX_VARIANT, playlist.variants.indexOf(variant))) +
		listOfNotNull(audio).map { StreamKey(HlsMultivariantPlaylist.GROUP_INDEX_AUDIO, playlist.audios.indexOf(it)) } +
		subtitles.map { StreamKey(HlsMultivariantPlaylist.GROUP_INDEX_SUBTITLE, playlist.subtitles.indexOf(it)) }
}

private fun chooseVariant(variants: List<Variant>, quality: Quality): Variant {
	// some streams also list pictures for fast forward
	val playable = variants.filter { it.format.roleFlags and C.ROLE_FLAG_TRICK_PLAY == 0 }
	val lowestHeight = playable.minOf { it.format.height }
	val maxHeight = quality.maxHeight.coerceAtLeast(lowestHeight)

	return playable
		.filter { it.format.height <= maxHeight }
		.maxWith(compareBy({ it.format.height }, { it.format.isPlayableEverywhere }, { it.format.bitrate }))
}

private fun chooseAudio(audios: List<Rendition>, wantsOriginal: Boolean): Rendition? {
	val preferred = audios.filter { audio ->
		val isGerman = (audio.format.language ?: GERMAN) == GERMAN
		isGerman != wantsOriginal
	}

	return preferred.ifEmpty { audios }.minWithOrNull(
		compareBy(
			{ it.format.describesVideo },
			{ it.format.selectionFlags and C.SELECTION_FLAG_DEFAULT == 0 }
		)
	)
}

/** Old devices can not play H.265. */
private val Format.isPlayableEverywhere: Boolean
	get() = "avc" in codecs.orEmpty()

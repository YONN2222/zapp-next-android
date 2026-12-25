package com.yonn2222.zapp.player

import android.net.Uri
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.session.MediaSession
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.collectLatest

/** What really plays: the player of this device or the one of a television. */
class PlayerOutput(private val ownPlayer: Player, private val mediaSession: MediaSession) {

	private val _player = MutableStateFlow(ownPlayer)
	val player: StateFlow<Player> = _player

	val isCasting: Boolean
		get() = player.value !== ownPlayer

	private var video: MediaItem.LocalConfiguration? = null

	/** Address of the video or path of a download, null if there is nothing to play. */
	val videoUri: Uri?
		get() = video?.uri

	/** Null if there is no video. */
	val position: Long?
		get() = player.value.takeIf { it.currentMediaItem != null }?.currentPosition

	fun has(item: MediaItem): Boolean = video == item.localConfiguration

	/** @param position [C.TIME_UNSET] for the newest part of a live stream */
	fun show(item: MediaItem, position: Long) {
		video = item.localConfiguration
		player.value.setMediaItem(item, position)
		player.value.prepare()
	}

	fun clear() {
		video = null
		player.value.stop()
		player.value.clearMediaItems()
	}

	/** The video has to be shown again afterwards. @param session null for the player of this device */
	fun moveTo(session: CastSession?) {
		val source = player.value
		val target = session?.player ?: ownPlayer

		// after casting nobody expects sound from the phone
		target.playWhenReady = session != null && source.playWhenReady
		target.trackSelectionParameters = source.trackSelectionParameters.buildUpon().clearOverrides().build()
		clear()
		mediaSession.player = target
		_player.value = target
	}
}

/** Keeps the listener at the player that is used at the moment, also when another device takes over. */
suspend fun StateFlow<Player>.listen(listener: Player.Listener) = collectLatest { player ->
	player.addListener(listener)
	try {
		awaitCancellation()
	} finally {
		player.removeListener(listener)
	}
}

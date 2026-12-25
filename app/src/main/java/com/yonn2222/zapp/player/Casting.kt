package com.yonn2222.zapp.player

import androidx.media3.common.Player
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow

class CastDevice(val id: String, val name: String, val isConnecting: Boolean)

/** @param player plays on the other device */
class CastSession(val deviceName: String, val player: Player)

/** The player of another device does not tell this itself. */
enum class CastResult { Ended, Failed }

/**
 * Finds televisions and plays on them. There are two versions of the function createCasting that builds
 * this, one with and one without the library of Google, see ZAPP_CAST in the README.
 */
interface Casting {

	/** Empty until [startSearch] is called. */
	val devices: StateFlow<List<CastDevice>>

	/** Null while everything plays on this device. */
	val session: StateFlow<CastSession?>
	val results: SharedFlow<CastResult>

	fun startSearch()
	fun stopSearch()
	fun connect(device: CastDevice)
	fun disconnect()

	/** Ends everything, this object can not be used any more. */
	fun release()
}

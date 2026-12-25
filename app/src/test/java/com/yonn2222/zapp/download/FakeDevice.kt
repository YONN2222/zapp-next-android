package com.yonn2222.zapp.download

import kotlinx.coroutines.flow.MutableSharedFlow

/** Network and storage of a device, changed by the tests. Starts with Wi-Fi and plenty of space. */
class FakeDevice(bytesOfOthers: suspend (showId: Int) -> Long = { 0 }) {

	var isConnected = true
	var isMetered = false
	var freeBytes = 100_000_000_000L

	private val changes = MutableSharedFlow<Unit>(extraBufferCapacity = 10)

	val conditions = DownloadConditions({ isConnected }, { isMetered }, { freeBytes }, bytesOfOthers, changes)

	fun tellAboutNewNetwork() {
		changes.tryEmit(Unit)
	}
}

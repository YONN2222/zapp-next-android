package com.yonn2222.zapp.player

import android.os.SystemClock
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

class SleepTimer(
	private val scope: CoroutineScope,
	private val currentMillis: () -> Long = SystemClock::elapsedRealtime,
	private val onEnded: () -> Unit
) {

	private val _endMillis = MutableStateFlow<Long?>(null)

	/** On the clock of [SystemClock.elapsedRealtime], null while the timer is off. */
	val endMillis: StateFlow<Long?> = _endMillis

	val timeLeft: Duration
		get() = ((_endMillis.value ?: return Duration.ZERO) - currentMillis()).milliseconds

	private var job: Job? = null

	fun start(duration: Duration) {
		job?.cancel()
		_endMillis.value = currentMillis() + duration.inWholeMilliseconds
		job = scope.launch {
			delay(duration)
			_endMillis.value = null
			onEnded()
		}
	}

	fun extend(duration: Duration) = start(timeLeft + duration)

	fun stop() {
		job?.cancel()
		_endMillis.value = null
	}
}

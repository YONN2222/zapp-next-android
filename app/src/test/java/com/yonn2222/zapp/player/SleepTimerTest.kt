package com.yonn2222.zapp.player

import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class SleepTimerTest {

	private var endCount = 0

	@Test
	fun extendedTimerEndsOnceAtItsNewTime() = runTest {
		val timer = createTimer()
		timer.start(15.minutes)
		advanceTimeBy(14.minutes)
		timer.extend(5.minutes)

		advanceTimeBy(5.minutes)
		assertEquals(0, endCount)
		assertEquals(1.minutes, timer.timeLeft)

		advanceTimeBy(1.minutes + 1.seconds)
		assertEquals(1, endCount)
		assertNull(timer.endMillis.value)
	}

	@Test
	fun stoppedTimerNeverEnds() = runTest {
		val timer = createTimer()
		timer.start(15.minutes)
		timer.stop()

		advanceTimeBy(20.minutes)

		assertEquals(0, endCount)
		assertNull(timer.endMillis.value)
	}

	private fun TestScope.createTimer() = SleepTimer(this, currentMillis = { currentTime }) { endCount++ }
}

package com.yonn2222.zapp.player

import org.junit.Assert.assertTrue
import org.junit.Test

private const val MEGABYTE = 1024 * 1024

class PlayerBufferTest {

	@Test
	fun bufferLeavesMostOfTheMemoryToTheApp() {
		for (memoryClass in listOf(64, 96, 128, 192, 256, 512)) {
			val normal = bufferSize(memoryClass, isSmallDevice = false).bytes
			val small = bufferSize(memoryClass, isSmallDevice = true).bytes

			assertTrue(normal <= memoryClass * MEGABYTE / 2)
			assertTrue(small < normal)
		}
	}
}

package com.yonn2222.zapp.data.network

import org.junit.Assert.assertEquals
import org.junit.Test

class MeteredNetworkTest {

	@Test
	fun aWholePageOfPicturesAsksTheSystemOnlyOnce() {
		var now = 10_000L
		var isMetered = true
		var questions = 0
		val network = MeteredNetwork({ now }) {
			questions++
			isMetered
		}

		assertEquals(List(50) { true }, List(50) { network.isUsed })
		assertEquals(1, questions)

		isMetered = false
		now += 2_000
		assertEquals(false, network.isUsed)
	}
}

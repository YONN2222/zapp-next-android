package com.yonn2222.zapp.ui.sync

import java.security.MessageDigest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class QrCodeTest {

	/** Another program has read exactly these pictures correctly. */
	@Test
	fun picturesAreThoseThatCanBeRead() {
		assertEquals("fab970823be4109b", checksum("https://cloud.example.org/login/v2/flow/" + "aB3".repeat(43)))
		assertEquals("98cbf498d31f5dad", checksum("a"))
		assertEquals("44705d501f59c942", checksum("x".repeat(321)))
		assertEquals("1974a617ba241299", checksum("ä€"))
	}

	@Test
	fun aTextWithoutRoomHasNoPicture() {
		assertNull(createQrCode("x".repeat(322)))
	}

	private fun checksum(text: String): String {
		val picture = createQrCode(text)!!.joinToString("\n") { row -> row.joinToString("") { if (it) "1" else "0" } }
		val hash = MessageDigest.getInstance("SHA-256").digest(picture.toByteArray())
		return hash.take(8).joinToString("") { "%02x".format(it) }
	}
}

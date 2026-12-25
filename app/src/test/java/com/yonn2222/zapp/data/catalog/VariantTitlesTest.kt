package com.yonn2222.zapp.data.catalog

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class VariantTitlesTest {

	@Test
	fun variantsAreRecognised() {
		assertTrue(isVariantTitle("Tatort (mit Audiodeskription)"))
		assertTrue(isVariantTitle("Folge 1 (Mit Gebärdensprache)"))
		assertTrue(isVariantTitle("Sherlock (Originalversion mit Untertiteln)"))
		assertTrue(isVariantTitle("Sherlock (OV)"))
	}

	@Test
	fun otherTitlesAreKept() {
		assertFalse(isVariantTitle("Gebärdensprache lernen"))
		assertFalse(isVariantTitle("Das Boot (2018)"))
		assertFalse(isVariantTitle("Rom (Ovid und die Liebe)"))
	}
}

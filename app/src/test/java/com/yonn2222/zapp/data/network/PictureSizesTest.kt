package com.yonn2222.zapp.data.network

import org.junit.Assert.assertEquals
import org.junit.Test

private const val ARD = "https://api.ardmediathek.de/image-service/images/urn:ard:image:1?w=960&ch=a"
private const val ZDF = "https://www.zdf.de/assets/hero-100~1280x720?cb=1"
private const val SRF = "https://il.srgssr.ch/images/?imageUrl=https%3A%2F%2Fa.ch%2Fa.jpg&format=jpg&width=480"
private const val ARTE = "https://api-cdn.arte.tv/img/v2/image/a/768x432?type=TEXT"

class PictureSizesTest {

	@Test
	fun theSmallestSharpSizeIsChosen() {
		assertEquals(ARD.replace("w=960", "w=360"), PictureSizes.address(ARD, 354))
		assertEquals(ARD.replace("w=960", "w=480"), PictureSizes.address(ARD, 510))
		assertEquals(ARD, PictureSizes.address(ARD, 3000))
		assertEquals(ZDF.replace("1280x720", "768x432"), PictureSizes.address(ZDF, 630))
		assertEquals(ZDF, PictureSizes.address(ZDF, 1200))
		assertEquals(ARTE.replace("768x432", "620x350"), PictureSizes.address(ARTE, 630))
		assertEquals(SRF, PictureSizes.address(SRF, 551))
		assertEquals(SRF.replace("width=480", "width=960"), PictureSizes.address(SRF, 1080))
	}

	@Test
	fun theLargestPictureOfZdfIsForTheLargePictureOfPhones() {
		val large = ZDF.replace("1280x720", "1920x1080")
		fun address(url: String, width: Int, height: Int, isMain: Boolean) =
			PictureSizes.address(url, PictureSizes.neededWidth(width, height, isMain))

		assertEquals(large, address(large, 1080, 1440, isMain = true))
		// only the address tells that there is one
		assertEquals(ZDF, address(ZDF, 1080, 1440, isMain = true))
		// the page of a film, and the picture behind the pages of a television
		assertEquals(ZDF, address(large, 1080, 607, isMain = true))
		assertEquals(ZDF, address(large, 1920, 1080, isMain = false))
	}

	@Test
	fun unknownServersAndSingleSizesStay() {
		listOf(
			"https://www.phoenix.de/a~10x10.jpg",
			"https://api-cdn.arte.tv/img/v2/image/a/300x450?type=TEXT",
			"https://www.zdf.de/a.jpg"
		).forEach { assertEquals(it, PictureSizes.address(it, 100)) }
	}

	@Test
	fun savingDataTakesOneStepLess() {
		assertEquals(ZDF.replace("1280x720", "384x216"), PictureSizes.address(ZDF, 630, isOneStepSmaller = true))
		assertEquals(ZDF.replace("1280x720", "384x216"), PictureSizes.address(ZDF, 100, isOneStepSmaller = true))
	}

	@Test
	fun theStoredOnesAreSearchedLargestFirst() {
		assertEquals(
			listOf(ZDF, ZDF.replace("1280x720", "768x432"), ZDF.replace("1280x720", "384x216")),
			PictureSizes.largestFirst(ZDF)
		)
	}
}

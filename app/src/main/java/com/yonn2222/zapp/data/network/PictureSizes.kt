package com.yonn2222.zapp.data.network

/** Smaller than the space is not visible, larger only takes longer. */
private const val SHARP_ENOUGH = 0.85

private const val LARGEST_OTHER_WIDTH = 1500

private val ARD_WIDTH = Regex("""(?<=[?&]w=)\d+""")
private val SRF_WIDTH = Regex("""(?<=&width=)\d+""")
private val ZDF_SIZE = Regex("""(?<=~)\d+x\d+""")
private val ARTE_SIZE = Regex("""(?<=/)\d+x\d+""")

/** The server knows only one size of the posters. */
private const val ARTE_POSTER = "/300x450"
private val ARTE_HEIGHTS = mapOf(384 to 216, 480 to 270, 620 to 350, 768 to 432, 940 to 530, 1280 to 720)

/** The same picture in all sizes that its server offers. The sources only store one address. */
object PictureSizes {

	/** The smallest size that is sharp in a space with this many real pixels. The given address for servers nobody knows. */
	fun address(url: String, pixelWidth: Int, isOneStepSmaller: Boolean = false): String {
		val sizes = sizes(url)
		if (sizes.isEmpty()) return url

		var index = sizes.indexOfFirst { (width, _) -> width >= pixelWidth * SHARP_ENOUGH }
		if (index == -1) index = sizes.lastIndex
		if (isOneStepSmaller) index = maxOf(0, index - 1)

		return sizes[index].second
	}

	/**
	 * @param height of the space, higher than wide on phones, where a landscape picture loses its sides
	 * @return the width a landscape picture needs there. Only the large picture of a page is worth the largest sizes.
	 */
	fun neededWidth(width: Int, height: Int?, isMainPicture: Boolean): Int {
		return if (isMainPicture) maxOf(width, (height ?: 0) * 16 / 9) else minOf(width, LARGEST_OTHER_WIDTH)
	}

	/** All addresses of the picture, the largest one first. */
	fun largestFirst(url: String): List<String> = sizes(url).map { it.second }.asReversed()

	/** Width and address, the smallest one first. */
	private fun sizes(url: String): List<Pair<Int, String>> = when {
		url.startsWith("https://api.ardmediathek.de/") ->
			replaced(url, ARD_WIDTH, listOf(240, 360, 480, 640, 960)) { "$it" }
		url.startsWith("https://il.srgssr.ch/images/") ->
			replaced(url, SRF_WIDTH, listOf(480, 960)) { "$it" }
		url.startsWith("https://www.zdf.de/") ->
			// not every picture has the largest size, only an address of that size tells
			replaced(url, ZDF_SIZE, listOfNotNull(384, 768, 1280, 1920.takeIf { "~1920x" in url })) { "${it}x${it * 9 / 16}" }
		url.startsWith("https://api-cdn.arte.tv/") && ARTE_POSTER !in url ->
			replaced(url, ARTE_SIZE, ARTE_HEIGHTS.keys.toList()) { "${it}x${ARTE_HEIGHTS.getValue(it)}" }
		else -> emptyList()
	}

	private fun replaced(url: String, part: Regex, widths: List<Int>, text: (Int) -> String): List<Pair<Int, String>> {
		val found = part.find(url) ?: return emptyList()

		return widths.map { it to url.replaceRange(found.range, text(it)) }
	}
}

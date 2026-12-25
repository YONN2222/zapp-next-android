package com.yonn2222.zapp.ui.sync

/** Modules in a row. All numbers here are those of version 11 with the lowest error correction in the standard. */
const val QR_SIZE = 61

private const val MAX_TEXT_BYTES = 321
private const val BLOCKS = 4
private const val DATA_PER_BLOCK = 81
private const val CORRECTION_PER_BLOCK = 20
private const val FORMAT_BITS = 0x77C4
private const val VERSION_BITS = 0x0BBF6

/**
 * A QR code for the address of a sign-in page. There is only one size, which has room for every such
 * address, so this needs no library.
 *
 * @return true for the dark modules, by row and column, or null if the text is too long
 */
fun createQrCode(text: String): List<BooleanArray>? {
	val bytes = text.toByteArray()
	return if (bytes.size > MAX_TEXT_BYTES) null else QrCode(addCorrection(toData(bytes))).modules
}

/** Four bits for the kind, 16 for the length, the text and four zeros, then the padding of the standard. */
private fun toData(text: ByteArray): IntArray {
	val content = listOf(text.size shr 8, text.size and 0xFF) + text.map { it.toInt() and 0xFF }
	val data = IntArray(BLOCKS * DATA_PER_BLOCK) { index -> if ((index - content.size) % 2 == 1) 0xEC else 0x11 }

	data[0] = 0x40 or (content[0] shr 4)
	for (index in content.indices) {
		val next = content.getOrNull(index + 1) ?: 0
		data[index + 1] = ((content[index] and 0x0F) shl 4) or (next shr 4)
	}
	return data
}

/** The bytes of the blocks take turns, first the data and then the correction. */
private fun addCorrection(data: IntArray): List<Int> {
	val blocks = data.toList().chunked(DATA_PER_BLOCK)
	val corrections = blocks.map(::correctionOf)

	return (0 until DATA_PER_BLOCK).flatMap { index -> blocks.map { it[index] } } +
		(0 until CORRECTION_PER_BLOCK).flatMap { index -> corrections.map { it[index] } }
}

/** Reed-Solomon: the rest of a division of polynomials. */
private fun correctionOf(block: List<Int>): IntArray {
	val divisor = IntArray(CORRECTION_PER_BLOCK).also { it[CORRECTION_PER_BLOCK - 1] = 1 }
	var root = 1
	repeat(CORRECTION_PER_BLOCK) {
		for (index in divisor.indices) {
			divisor[index] = multiply(divisor[index], root) xor (divisor.getOrNull(index + 1) ?: 0)
		}
		root = multiply(root, 2)
	}

	val rest = IntArray(CORRECTION_PER_BLOCK)
	for (byte in block) {
		val factor = byte xor rest[0]
		for (index in rest.indices) {
			rest[index] = (rest.getOrNull(index + 1) ?: 0) xor multiply(divisor[index], factor)
		}
	}
	return rest
}

/** In the field with 256 numbers that QR codes use. */
private fun multiply(first: Int, second: Int): Int {
	var result = 0
	for (bit in 7 downTo 0) {
		result = (result shl 1) xor ((result shr 7) * 0x11D)
		if ((second shr bit) and 1 == 1) result = result xor first
	}
	return result
}

private class QrCode(codewords: List<Int>) {

	val modules = List(QR_SIZE) { BooleanArray(QR_SIZE) }
	private val isFixed = List(QR_SIZE) { BooleanArray(QR_SIZE) }

	init {
		for (index in 0 until QR_SIZE) {
			set(6, index, index % 2 == 0)
			set(index, 6, index % 2 == 0)
		}
		listOf(3 to 3, 3 to QR_SIZE - 4, QR_SIZE - 4 to 3).forEach { (row, column) -> drawCorner(row, column) }
		listOf(6 to 30, 30 to 6, 30 to 30, 30 to 54, 54 to 30, 54 to 54).forEach { (row, column) -> drawMark(row, column) }
		drawFormat()
		drawVersion()
		drawCodewords(codewords)
	}

	private fun set(row: Int, column: Int, isDark: Boolean) {
		modules[row][column] = isDark
		isFixed[row][column] = true
	}

	private fun distance(rows: Int, columns: Int) = maxOf(kotlin.math.abs(rows), kotlin.math.abs(columns))

	private fun drawCorner(centerRow: Int, centerColumn: Int) {
		for (row in -4..4) for (column in -4..4) {
			if (centerRow + row in 0 until QR_SIZE && centerColumn + column in 0 until QR_SIZE) {
				set(centerRow + row, centerColumn + column, distance(row, column) !in setOf(2, 4))
			}
		}
	}

	private fun drawMark(centerRow: Int, centerColumn: Int) {
		for (row in -2..2) for (column in -2..2) {
			set(centerRow + row, centerColumn + column, distance(row, column) != 1)
		}
	}

	private fun drawFormat() {
		for (bit in 0..14) {
			val isDark = (FORMAT_BITS shr bit) and 1 == 1
			// both leave out the line at 6
			val row = if (bit < 6) bit else bit + 1
			val column = if (bit < 9) 15 - bit else 14 - bit

			if (bit < 8) set(row, 8, isDark) else set(8, column, isDark)
			if (bit < 8) set(8, QR_SIZE - 1 - bit, isDark) else set(QR_SIZE - 15 + bit, 8, isDark)
		}
		set(QR_SIZE - 8, 8, true)
	}

	private fun drawVersion() {
		for (bit in 0..17) {
			val isDark = (VERSION_BITS shr bit) and 1 == 1
			val far = QR_SIZE - 11 + bit % 3
			set(bit / 3, far, isDark)
			set(far, bit / 3, isDark)
		}
	}

	/** In columns of two from the right to the left, up and down in turns. */
	private fun drawCodewords(codewords: List<Int>) {
		val bits = codewords.flatMap { byte -> (7 downTo 0).map { (byte shr it) and 1 == 1 } }.iterator()
		val rightColumns = (QR_SIZE - 1 downTo 8 step 2) + (5 downTo 1 step 2)

		rightColumns.forEachIndexed { index, right ->
			val rows = if (index % 2 == 0) QR_SIZE - 1 downTo 0 else 0 until QR_SIZE
			for (row in rows) for (column in listOf(right, right - 1)) {
				if (!isFixed[row][column]) {
					// a pattern over everything keeps large areas from having one colour
					modules[row][column] = bits.next() != ((row + column) % 2 == 0)
				}
			}
		}
	}
}

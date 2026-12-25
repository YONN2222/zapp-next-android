package com.yonn2222.zapp.ui.theme

import androidx.compose.runtime.Composable
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.yonn2222.zapp.R

private val Barlow = FontFamily(
	Font(R.font.barlow_regular, FontWeight.Normal),
	Font(R.font.barlow_medium, FontWeight.Medium),
	Font(R.font.barlow_semibold, FontWeight.SemiBold)
)

private val BarlowCondensed = FontFamily(
	Font(R.font.barlow_condensed_semibold, FontWeight.SemiBold)
)

object KinoType {
	val Display = condensed(size = 60, lineHeight = 57)
	val Title = condensed(size = 46, lineHeight = 46)
	val WideHeroTitle = condensed(size = 44, lineHeight = 46)
	val Header = condensed(size = 28, lineHeight = 32)

	/** Large picture on televisions. */
	val StageTitle = condensed(size = 52, lineHeight = 53)
	val StageFacts = barlow(FontWeight.Medium, size = 16, lineHeight = 22)

	val LiveTitle = barlow(FontWeight.SemiBold, size = 24, lineHeight = 28)
	val RowTitle = barlow(FontWeight.SemiBold, size = 19, lineHeight = 24)
	val ListTitle = barlow(FontWeight.SemiBold, size = 17, lineHeight = 20)
	val Button = barlow(FontWeight.SemiBold, size = 16, lineHeight = 20)
	val CardTitle = barlow(FontWeight.SemiBold, size = 15, lineHeight = 20)

	val Category = barlow(FontWeight.Medium, size = 17, lineHeight = 22)
	val NavLabel = barlow(FontWeight.Medium, size = 12, lineHeight = 16)

	val Facts = barlow(FontWeight.Normal, size = 16, lineHeight = 22)
	val Body = barlow(FontWeight.Normal, size = 15, lineHeight = 22)
	val Meta = barlow(FontWeight.Normal, size = 14, lineHeight = 18)
	val CardMeta = barlow(FontWeight.Normal, size = 13, lineHeight = 17)

	/** All digits have the same width, so a running time does not shake. */
	val TimeCode = Meta.copy(fontFeatureSettings = "tnum")

	/** Inside of the round arrows of the player. */
	val SkipLength = barlow(FontWeight.SemiBold, size = 11, lineHeight = 12)

	private fun barlow(weight: FontWeight, size: Int, lineHeight: Int) = TextStyle(
		fontFamily = Barlow,
		fontWeight = weight,
		fontSize = size.sp,
		lineHeight = lineHeight.sp
	)

	private fun condensed(size: Int, lineHeight: Int) = TextStyle(
		fontFamily = BarlowCondensed,
		fontWeight = FontWeight.SemiBold,
		fontSize = size.sp,
		lineHeight = lineHeight.sp
	)
}

/** Second line of cards. From the sofa it has to be larger. */
val cardMetaStyle: TextStyle
	@Composable get() = if (isTelevision()) KinoType.Meta else KinoType.CardMeta

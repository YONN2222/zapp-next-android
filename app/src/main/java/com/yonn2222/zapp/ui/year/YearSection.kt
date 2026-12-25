package com.yonn2222.zapp.ui.year

import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.yonn2222.zapp.R
import com.yonn2222.zapp.data.history.YearInReview
import com.yonn2222.zapp.data.history.yearOfCard
import com.yonn2222.zapp.ui.theme.KinoColors
import com.yonn2222.zapp.ui.theme.KinoSpacing
import com.yonn2222.zapp.ui.theme.KinoType

/** The years on the page "Statistik", or one sentence if the running season has too little. */
@Composable
fun YearSection(years: List<YearInReview>) {
	years.forEach { YearCard(it) }

	val season = yearOfCard()
	if (season != null && years.none { it.year == season }) {
		Text(
			text = stringResource(R.string.year_too_little),
			modifier = Modifier
				.padding(horizontal = KinoSpacing.PageMargin)
				.padding(top = KinoSpacing.AboveRow),
			color = KinoColors.TextSecondary,
			style = KinoType.Body
		)
	}
}

package com.yonn2222.zapp.ui.year

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.yonn2222.zapp.R
import com.yonn2222.zapp.data.history.YearInReview
import com.yonn2222.zapp.ui.components.clearGlass
import com.yonn2222.zapp.ui.components.kinoClickable
import com.yonn2222.zapp.ui.theme.KinoColors
import com.yonn2222.zapp.ui.theme.KinoShapes
import com.yonn2222.zapp.ui.theme.KinoSpacing
import com.yonn2222.zapp.ui.theme.KinoType

/** Opens the pages of one year, on home and in "Statistik". */
@Composable
fun YearCard(review: YearInReview) {
	var isOpen by rememberSaveable { mutableStateOf(false) }

	Row(
		modifier = Modifier
			.padding(horizontal = KinoSpacing.PageMargin)
			.padding(top = KinoSpacing.AboveRow)
			.fillMaxWidth()
			.kinoClickable(KinoShapes.Panel, onClick = { isOpen = true })
			.clearGlass(KinoShapes.Panel)
			.padding(20.dp),
		horizontalArrangement = Arrangement.spacedBy(14.dp),
		verticalAlignment = Alignment.CenterVertically
	) {
		Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
			Text(stringResource(R.string.year_title), style = KinoType.Header)
			Text(
				text = stringResource(R.string.year_card_text, review.year),
				color = KinoColors.TextSecondary,
				style = KinoType.Meta
			)
		}
		Icon(painterResource(R.drawable.lucide_chevron_right), null, Modifier.size(20.dp))
	}

	if (isOpen) {
		YearStoryDialog(review, onDismiss = { isOpen = false })
	}
}

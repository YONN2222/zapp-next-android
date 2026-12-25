package com.yonn2222.zapp.ui.year

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.yonn2222.zapp.R
import com.yonn2222.zapp.data.history.YearInReview
import com.yonn2222.zapp.data.history.YearPage
import com.yonn2222.zapp.ui.components.PrimaryButton
import com.yonn2222.zapp.ui.settings.SwitchRow
import com.yonn2222.zapp.ui.theme.KinoColors
import com.yonn2222.zapp.ui.theme.KinoSpacing
import com.yonn2222.zapp.ui.theme.KinoType
import com.yonn2222.zapp.ui.theme.isTelevision
import kotlinx.coroutines.launch

/** The last page, with the picture to share. */
@Composable
fun YearSummary(review: YearInReview) {
	val context = LocalContext.current
	val texts = YearTexts(context, review)
	var showsTitles by rememberSaveable { mutableStateOf(true) }
	val scope = rememberCoroutineScope()
	val sentence = texts.sentence(YearPage.Summary)

	Column(
		modifier = Modifier
			.widthIn(max = 440.dp)
			.verticalScroll(rememberScrollState())
			.padding(vertical = 12.dp),
		verticalArrangement = Arrangement.spacedBy(18.dp),
		horizontalAlignment = Alignment.CenterHorizontally
	) {
		Column(
			modifier = Modifier.clearAndSetSemantics { contentDescription = sentence },
			verticalArrangement = Arrangement.spacedBy(8.dp),
			horizontalAlignment = Alignment.CenterHorizontally
		) {
			Text(texts.heading(YearPage.Summary), style = KinoType.Header, textAlign = TextAlign.Center)
			texts.summaryLines(showsTitles = true).forEach { (heading, value) ->
				Column(horizontalAlignment = Alignment.CenterHorizontally) {
					Text(heading, color = KinoColors.TextSecondary, style = KinoType.CardMeta)
					Text(
						text = value,
						style = KinoType.ListTitle,
						maxLines = 2,
						overflow = TextOverflow.Ellipsis,
						textAlign = TextAlign.Center
					)
				}
			}
		}

		// a television has nowhere to share to
		if (!isTelevision()) {
			SwitchRow(
				title = stringResource(R.string.year_titles_on_picture),
				isOn = showsTitles,
				onClick = { showsTitles = !showsTitles }
			)
			PrimaryButton(
				text = stringResource(R.string.share),
				icon = R.drawable.lucide_share_2,
				onClick = { scope.launch { shareYearPicture(context, review, showsTitles) } },
				modifier = Modifier
					.fillMaxWidth()
					.padding(horizontal = KinoSpacing.PageMargin)
			)
		}
	}
}

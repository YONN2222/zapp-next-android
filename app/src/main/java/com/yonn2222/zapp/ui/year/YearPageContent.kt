package com.yonn2222.zapp.ui.year

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.yonn2222.zapp.data.history.YearInReview
import com.yonn2222.zapp.data.history.YearPage
import com.yonn2222.zapp.ui.components.LandscapeImage
import com.yonn2222.zapp.ui.history.watchedTime
import com.yonn2222.zapp.ui.theme.KinoColors
import com.yonn2222.zapp.ui.theme.KinoType

/** One page before the summary. The screen reader reads it as one sentence. */
@Composable
fun YearPageContent(review: YearInReview, page: YearPage) {
	val context = LocalContext.current
	val texts = YearTexts(context, review)
	val sentence = texts.sentence(page)

	Column(
		modifier = Modifier
			.widthIn(max = 440.dp)
			.padding(horizontal = 12.dp)
			.clearAndSetSemantics { contentDescription = sentence },
		verticalArrangement = Arrangement.spacedBy(18.dp),
		horizontalAlignment = Alignment.CenterHorizontally
	) {
		Text(texts.heading(page), color = KinoColors.TextSecondary, style = KinoType.RowTitle)

		if (page == YearPage.Shows) {
			Ranking(review)
			return@Column
		}

		val seriesCover = review.topSeries?.imageUrl
		if (page == YearPage.Series && seriesCover != null) {
			LandscapeImage(seriesCover, progress = null, modifier = Modifier.fillMaxWidth(), isMainPicture = true)
		}
		if (page == YearPage.Hours) {
			CountingNumber(review.seconds / 3600)
		} else {
			Text(
				text = texts.value(page),
				style = KinoType.Display.copy(textAlign = TextAlign.Center),
				maxLines = 3,
				overflow = TextOverflow.Ellipsis,
				autoSize = TextAutoSize.StepBased(minFontSize = 30.sp, maxFontSize = KinoType.Display.fontSize)
			)
		}
		Text(texts.detail(page), style = KinoType.Facts, textAlign = TextAlign.Center)
	}
}

@Composable
private fun Ranking(review: YearInReview) {
	val context = LocalContext.current

	review.topShows.forEachIndexed { place, show ->
		Row(
			horizontalArrangement = Arrangement.spacedBy(12.dp),
			verticalAlignment = Alignment.CenterVertically
		) {
			Text((place + 1).toString(), Modifier.width(36.dp), style = KinoType.Header)
			Text(
				text = show.title,
				modifier = Modifier.weight(1f),
				style = KinoType.ListTitle,
				maxLines = 2,
				overflow = TextOverflow.Ellipsis
			)
			Text(watchedTime(context, show.seconds), color = KinoColors.TextSecondary, style = KinoType.CardMeta)
		}
	}
}

/** Counts up to the value. With reduced motion the system lets it stand there at once. */
@Composable
private fun CountingNumber(value: Int) {
	val shown = remember { Animatable(0f) }

	LaunchedEffect(value) { shown.animateTo(value.toFloat(), tween(900)) }
	Text(shown.value.toInt().toString(), style = KinoType.Display.copy(fontFeatureSettings = "tnum"))
}

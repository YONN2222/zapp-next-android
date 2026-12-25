package com.yonn2222.zapp.ui.classic

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.yonn2222.zapp.R
import com.yonn2222.zapp.data.catalog.withoutSeries
import com.yonn2222.zapp.data.library.MediathekShow
import com.yonn2222.zapp.data.search.ShowImages
import com.yonn2222.zapp.data.settings.AppSettings
import com.yonn2222.zapp.data.settings.ClassicFact
import com.yonn2222.zapp.data.settings.ClassicLook
import com.yonn2222.zapp.data.settings.ClassicTap
import com.yonn2222.zapp.ui.components.LandscapeImage
import com.yonn2222.zapp.ui.components.clearGlass
import com.yonn2222.zapp.ui.components.inOneParagraph
import com.yonn2222.zapp.ui.components.kinoClickable
import com.yonn2222.zapp.ui.theme.KinoColors
import com.yonn2222.zapp.ui.theme.KinoShapes
import com.yonn2222.zapp.ui.theme.KinoSpacing
import com.yonn2222.zapp.ui.theme.KinoType
import com.yonn2222.zapp.ui.theme.cardMetaStyle
import org.koin.compose.koinInject

/** A long press does what a tap does not do, so both are always possible. */
@Composable
fun ClassicRow(
	show: MediathekShow,
	look: ClassicLook,
	facts: Set<ClassicFact>,
	tapAction: ClassicTap,
	isSaved: Boolean,
	onDetailsClick: () -> Unit,
	onPlayClick: () -> Unit,
	onSaveClick: () -> Unit,
	onChooseCollection: () -> Unit
) {
	val opensDetails = tapAction == ClassicTap.Details
	val isCompact = look == ClassicLook.Compact

	Row(
		modifier = Modifier
			.padding(horizontal = KinoSpacing.PageMargin)
			.padding(top = if (isCompact) 6.dp else 8.dp)
			.fillMaxWidth()
			.kinoClickable(
				shape = KinoShapes.Panel,
				longClickLabel = stringResource(if (opensDetails) R.string.tap_play else R.string.tap_details),
				onLongClick = if (opensDetails) onPlayClick else onDetailsClick,
				onClick = if (opensDetails) onDetailsClick else onPlayClick
			)
			.clearGlass(KinoShapes.Panel)
			.heightIn(min = 48.dp)
			.padding(start = 16.dp, end = 4.dp)
			.padding(vertical = if (isCompact) 6.dp else 12.dp),
		horizontalArrangement = Arrangement.spacedBy(14.dp),
		verticalAlignment = Alignment.CenterVertically
	) {
		if (look == ClassicLook.WithPicture) {
			ShowPicture(show, Modifier.width(112.dp))
		}
		Column(Modifier.weight(1f), Arrangement.spacedBy(2.dp)) {
			Text(
				text = if (ClassicFact.Topic in facts) show.title.withoutSeries(show.topic) else show.title,
				style = KinoType.Button,
				maxLines = if (isCompact) 1 else 2,
				overflow = TextOverflow.Ellipsis
			)
			RowText(factsText(show, facts), maxLines = 1)
			if (look == ClassicLook.WithPicture && ClassicFact.Description in facts) {
				RowText(show.description.orEmpty().inOneParagraph(), maxLines = 3)
			}
		}
		SaveIcon(show.title, isSaved, onSaveClick, onChooseCollection)
	}
}

/** "Merken" as a plus, a long press offers the collections. */
@Composable
private fun SaveIcon(title: String, isSaved: Boolean, onClick: () -> Unit, onLongClick: () -> Unit) {
	val name = stringResource(if (isSaved) R.string.remove_from_list else R.string.add_to_list)

	Box(
		modifier = Modifier
			.size(48.dp)
			.kinoClickable(
				shape = KinoShapes.Capsule,
				longClickLabel = stringResource(R.string.add_to_collection),
				onLongClick = onLongClick,
				onClick = onClick
			)
			.semantics { contentDescription = "$name, $title" },
		contentAlignment = Alignment.Center
	) {
		Icon(painterResource(if (isSaved) R.drawable.lucide_check else R.drawable.lucide_plus), null, Modifier.size(22.dp))
	}
}

@Composable
private fun RowText(text: String, maxLines: Int) {
	if (text.isNotBlank()) {
		Text(
			text = text,
			color = KinoColors.TextSecondary,
			style = KinoType.Meta,
			maxLines = maxLines,
			overflow = TextOverflow.Ellipsis
		)
	}
}

/** Shows the channel until there is a picture. */
@Composable
private fun ShowPicture(show: MediathekShow, modifier: Modifier) {
	val imageUrl = showImageUrl(show)

	Box(modifier, contentAlignment = Alignment.Center) {
		LandscapeImage(imageUrl, progress = null, Modifier.fillMaxWidth())
		if (imageUrl == null) {
			Text(show.channel, color = KinoColors.TextSecondary, style = cardMetaStyle, textAlign = TextAlign.Center)
		}
	}
}

/** @return null while loading and if there is no image */
@Composable
fun showImageUrl(show: MediathekShow, showImages: ShowImages = koinInject()): String? {
	val url by produceState<String?>(null, show.apiId) { value = showImages.loadUrl(show) }
	return url
}

@Composable
fun shownFacts(settings: AppSettings): Set<ClassicFact> {
	return settings.classicFacts
		.filterValues { it.value.collectAsState().value }
		.keys
}

/** Facts in one line, for example "ZDF, SOKO Wismar, vor 2 Tagen, 43 Min.". */
@Composable
fun factsText(show: MediathekShow, facts: Set<ClassicFact>): String {
	val minutes = (show.duration?.toIntOrNull() ?: 0) / 60
	val texts = mapOf(
		ClassicFact.Channel to show.channel,
		ClassicFact.Topic to show.topic.takeIf { it.isNotBlank() && it != show.title },
		ClassicFact.Date to if (show.timestamp > 0) show.formattedTimestamp.toString() else null,
		ClassicFact.Duration to if (minutes > 0) stringResource(R.string.minutes, minutes) else null
	)

	return texts.filterKeys { it in facts }.values.filterNotNull().joinToString(", ")
}

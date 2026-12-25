package com.yonn2222.zapp.ui.search

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.Hyphens
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.yonn2222.zapp.R
import com.yonn2222.zapp.data.catalog.CATEGORY_PAGES
import com.yonn2222.zapp.data.catalog.CatalogPage
import com.yonn2222.zapp.data.settings.CATEGORIES
import com.yonn2222.zapp.data.settings.CLASSIC_MODE
import com.yonn2222.zapp.data.settings.GENRES
import com.yonn2222.zapp.data.settings.RECENT_SEARCHES
import com.yonn2222.zapp.ui.components.GlassButton
import com.yonn2222.zapp.ui.components.cover
import com.yonn2222.zapp.ui.components.itemsPerLine
import com.yonn2222.zapp.ui.components.kinoClickable
import com.yonn2222.zapp.ui.components.rowTitles
import com.yonn2222.zapp.ui.home.categoryTitle
import com.yonn2222.zapp.ui.settings.SettingRow
import com.yonn2222.zapp.ui.settings.SettingsHeading
import com.yonn2222.zapp.ui.theme.KinoColors
import com.yonn2222.zapp.ui.theme.KinoShapes
import com.yonn2222.zapp.ui.theme.KinoSpacing
import com.yonn2222.zapp.ui.theme.KinoType

/** Groups of the table that at least one broadcaster always has. */
private val genres = listOf(
	"crime", "comedy", "drama", "romance", "fantasy", "action", "history", "science", "nature", "travel",
	"society", "culture", "true_crime", "kids"
)

/** What the search offers as long as nothing is entered. */
fun LazyListScope.searchStart(
	sections: List<String>,
	recentSearches: List<String>,
	onSearchClick: (String) -> Unit,
	onForgetClick: (String) -> Unit,
	onCategoryClick: (CatalogPage) -> Unit,
	onGenreClick: (group: String) -> Unit,
	onClassicClick: () -> Unit,
	onCustomizeClick: () -> Unit
) {
	if (sections.isEmpty()) {
		item { AllHidden(onCustomizeClick) }
	}

	sections.forEach { section ->
		when (section) {
			RECENT_SEARCHES -> if (recentSearches.isNotEmpty()) {
				item { SettingsHeading(stringResource(R.string.recent_searches)) }
				items(recentSearches, key = { it }) { query ->
					RecentSearch(query, { onSearchClick(query) }, { onForgetClick(query) })
				}
			}
			CATEGORIES -> item {
				SettingsHeading(stringResource(R.string.categories))
				TileLine(CATEGORY_PAGES, itemsPerLine = 3, { stringResource(categoryTitle(it)) }, onCategoryClick)
			}
			GENRES -> item {
				val itemsPerLine = itemsPerLine(isPoster = false)
				SettingsHeading(stringResource(R.string.genres))
				genres.chunked(itemsPerLine).forEach { line ->
					TileLine(line, itemsPerLine, { stringResource(rowTitles.getValue(it)) }, onGenreClick)
				}
			}
			CLASSIC_MODE -> item {
				SettingRow(
					title = stringResource(R.string.whole_mediathek_as_list),
					onClick = onClassicClick,
					modifier = Modifier
				)
			}
		}
	}
}

@Composable
private fun RecentSearch(query: String, onClick: () -> Unit, onForgetClick: () -> Unit) {
	Row(Modifier.padding(start = KinoSpacing.PageMargin, end = KinoSpacing.PageMargin - 14.dp), verticalAlignment = Alignment.CenterVertically) {
		Row(
			modifier = Modifier
				.weight(1f)
				.kinoClickable(KinoShapes.Capsule, onClick = onClick)
				.heightIn(min = 48.dp),
			horizontalArrangement = Arrangement.spacedBy(14.dp),
			verticalAlignment = Alignment.CenterVertically
		) {
			Icon(painterResource(R.drawable.lucide_history), null, Modifier.size(20.dp), tint = KinoColors.TextSecondary)
			Text(query, style = KinoType.Facts, maxLines = 1, overflow = TextOverflow.Ellipsis)
		}
		Box(
			modifier = Modifier
				.size(48.dp)
				.kinoClickable(KinoShapes.Capsule, onClick = onForgetClick),
			contentAlignment = Alignment.Center
		) {
			Icon(
				painter = painterResource(R.drawable.lucide_x),
				contentDescription = stringResource(R.string.forget_search, query),
				modifier = Modifier.size(18.dp),
				tint = KinoColors.TextSecondary
			)
		}
	}
}

/** Tiles of the same size next to each other. */
@Composable
private fun <T> TileLine(entries: List<T>, itemsPerLine: Int, title: @Composable (T) -> String, onClick: (T) -> Unit) {
	Row(
		modifier = Modifier
			.fillMaxWidth()
			.padding(horizontal = KinoSpacing.PageMargin)
			.padding(bottom = KinoSpacing.BetweenItems)
			.height(IntrinsicSize.Min),
		horizontalArrangement = Arrangement.spacedBy(KinoSpacing.BetweenItems)
	) {
		entries.forEach { entry ->
			Box(
				modifier = Modifier
					.weight(1f)
					.fillMaxHeight()
					.heightIn(min = 64.dp)
					.kinoClickable(KinoShapes.Cover) { onClick(entry) }
					.background(KinoColors.Surface, KinoShapes.Cover)
					.cover()
					.padding(horizontal = 4.dp, vertical = 8.dp),
				contentAlignment = Alignment.Center
			) {
				Text(title(entry), style = KinoType.Button.copy(hyphens = Hyphens.Auto), textAlign = TextAlign.Center)
			}
		}
		// the last tiles are not wider than the others
		repeat(itemsPerLine - entries.size) { Spacer(Modifier.weight(1f)) }
	}
}

@Composable
private fun AllHidden(onCustomizeClick: () -> Unit) {
	Text(
		text = stringResource(R.string.all_hidden),
		modifier = Modifier.padding(horizontal = KinoSpacing.PageMargin, vertical = 24.dp),
		style = KinoType.Facts
	)
	GlassButton(
		text = stringResource(R.string.customize_search),
		icon = R.drawable.lucide_sliders_horizontal,
		onClick = onCustomizeClick,
		modifier = Modifier.padding(horizontal = KinoSpacing.PageMargin)
	)
}

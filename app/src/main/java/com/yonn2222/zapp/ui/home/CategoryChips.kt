package com.yonn2222.zapp.ui.home

import androidx.annotation.StringRes
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.yonn2222.zapp.R
import com.yonn2222.zapp.data.catalog.CATEGORY_PAGES
import com.yonn2222.zapp.data.catalog.CatalogPage
import com.yonn2222.zapp.ui.components.GlassSurface
import com.yonn2222.zapp.ui.components.kinoClickable
import com.yonn2222.zapp.ui.theme.KinoShapes
import com.yonn2222.zapp.ui.theme.KinoSpacing
import com.yonn2222.zapp.ui.theme.KinoType
import dev.chrisbanes.haze.HazeState

/** @return title of a category page */
@StringRes
fun categoryTitle(page: CatalogPage): Int = when (page) {
	CatalogPage.Home, CatalogPage.Kids -> R.string.nav_home
	CatalogPage.Series -> R.string.category_series
	CatalogPage.Films -> R.string.category_films
	CatalogPage.Documentaries -> R.string.category_documentaries
}

@Composable
fun CategoryChips(
	behind: HazeState,
	onCategoryClick: (CatalogPage) -> Unit,
	modifier: Modifier = Modifier
) {
	Row(
		modifier = modifier
			.horizontalScroll(rememberScrollState())
			.padding(horizontal = KinoSpacing.PageMargin),
		horizontalArrangement = Arrangement.spacedBy(8.dp)
	) {
		CATEGORY_PAGES.forEach { page ->
			GlassSurface(
				behind = behind,
				shape = KinoShapes.Capsule,
				modifier = Modifier
					.minimumInteractiveComponentSize()
					.kinoClickable(KinoShapes.Capsule) { onCategoryClick(page) }
					.heightIn(min = 36.dp)
			) {
				Text(
					text = stringResource(categoryTitle(page)),
					modifier = Modifier
						.align(Alignment.Center)
						.padding(horizontal = 16.dp),
					style = KinoType.Category,
					maxLines = 1
				)
			}
		}
	}
}

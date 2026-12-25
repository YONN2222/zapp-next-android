package com.yonn2222.zapp.ui.home

import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.yonn2222.zapp.R
import com.yonn2222.zapp.ui.components.RowSection
import com.yonn2222.zapp.ui.components.clearGlass
import com.yonn2222.zapp.ui.components.kinoClickable
import com.yonn2222.zapp.ui.components.rowTitles
import com.yonn2222.zapp.ui.theme.KinoShapes
import com.yonn2222.zapp.ui.theme.KinoType

/** The genres as one row at the end of home. Nothing is loaded before one is opened. */
@Composable
fun GenreChips(genres: List<String>, onGenreClick: (String) -> Unit) {
	RowSection(stringResource(R.string.browse_by_genre)) {
		items(genres, key = { it }) { genre ->
			Text(
				text = stringResource(rowTitles.getValue(genre)),
				modifier = Modifier
					.minimumInteractiveComponentSize()
					.kinoClickable(KinoShapes.Capsule) { onGenreClick(genre) }
					.clearGlass(KinoShapes.Capsule)
					.heightIn(min = 36.dp)
					.wrapContentHeight(Alignment.CenterVertically)
					.padding(horizontal = 16.dp),
				style = KinoType.Category,
				maxLines = 1
			)
		}
	}
}

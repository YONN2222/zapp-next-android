package com.yonn2222.zapp.ui.components

import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.yonn2222.zapp.R
import com.yonn2222.zapp.data.catalog.CURRENT_TOPICS
import com.yonn2222.zapp.data.catalog.JoinedRow
import com.yonn2222.zapp.data.settings.BECAUSE_WATCHED
import com.yonn2222.zapp.data.settings.EXPIRING_SOON
import com.yonn2222.zapp.data.settings.FOR_YOU

/** By the keys of the groups in row-groups.json. */
val rowTitles: Map<String, Int> = mapOf(
	CURRENT_TOPICS to R.string.current_topics,
	"top_series" to R.string.row_top_series,
	"top_films" to R.string.row_top_films,
	"top_docs" to R.string.row_top_docs,
	"christmas" to R.string.row_christmas,
	"new" to R.string.row_new,
	"popular" to R.string.row_popular,
	"crime" to R.string.row_crime,
	"comedy" to R.string.row_comedy,
	"drama" to R.string.row_drama,
	"romance" to R.string.row_romance,
	"coming_of_age" to R.string.row_coming_of_age,
	"fantasy" to R.string.row_fantasy,
	"action" to R.string.row_action,
	"classics" to R.string.row_classics,
	"awarded" to R.string.row_awarded,
	"true_crime" to R.string.row_true_crime,
	"history" to R.string.row_history,
	"science" to R.string.row_science,
	"nature" to R.string.row_nature,
	"travel" to R.string.row_travel,
	"society" to R.string.row_society,
	"culture" to R.string.row_culture,
	"people" to R.string.row_people,
	"news" to R.string.row_news,
	"shows" to R.string.row_shows,
	"sport" to R.string.row_sport,
	"kids" to R.string.row_kids,
	"region" to R.string.row_region,
	"last_chance" to R.string.row_last_chance
)

@Composable
fun rowTitle(row: JoinedRow): String {
	// the only row whose title names a show
	if (row.group == BECAUSE_WATCHED) {
		return stringResource(R.string.because_watched, row.title)
	}

	@StringRes val title = when (row.group) {
		FOR_YOU -> R.string.row_for_you
		EXPIRING_SOON -> R.string.row_expiring
		else -> rowTitles[row.group]
	}
	val name = if (title == null) row.title else stringResource(title)
	val only = row.onlyFrom ?: return name
	return stringResource(R.string.row_of_broadcaster, name, only.displayName)
}

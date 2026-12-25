package com.yonn2222.zapp.ui.search

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.yonn2222.zapp.R
import com.yonn2222.zapp.data.catalog.Broadcaster
import com.yonn2222.zapp.data.search.SearchFilter
import com.yonn2222.zapp.data.search.api.request.MediathekChannel
import com.yonn2222.zapp.ui.components.GlassChip
import com.yonn2222.zapp.ui.theme.KinoSpacing

/** Names of the broadcasters by their keys in a [SearchFilter]. */
val catalogBroadcasters: Map<String, String> = Broadcaster.entries.associate {
	it.key to it.displayName
}
val mediathekChannels: Map<String, String> = MediathekChannel.entries.associate { it.apiId to it.title }

/** Opens the filter and shows every active part of it, a tap removes that part. */
@Composable
fun FilterChips(
	filter: SearchFilter,
	broadcasters: Map<String, String>,
	onChange: (SearchFilter) -> Unit,
	hint: String? = null,
	moreChips: @Composable () -> Unit = {}
) {
	var isOpen by rememberSaveable { mutableStateOf(false) }

	FlowRow(Modifier.padding(horizontal = KinoSpacing.PageMargin), Arrangement.spacedBy(8.dp)) {
		GlassChip(stringResource(R.string.filter), onClick = { isOpen = true }, icon = R.drawable.lucide_funnel)
		filterParts(filter, broadcasters).forEach { part ->
			GlassChip(
				text = part.text,
				onClick = { onChange(part.filterWithoutIt) },
				icon = R.drawable.lucide_x,
				clickLabel = stringResource(R.string.filter_remove)
			)
		}
		moreChips()
	}

	if (isOpen) {
		FilterPanel(filter, broadcasters, onChange, onDismiss = { isOpen = false }, hint = hint)
	}
}

class FilterPart(val text: String, val filterWithoutIt: SearchFilter)

/** Everything the filter asks for, in words. */
@Composable
fun filterParts(filter: SearchFilter, broadcasters: Map<String, String>): List<FilterPart> {
	val broadcasterParts = broadcasters.filterKeys { it in filter.broadcasters }.map { (key, name) ->
		FilterPart(name, filter.copy(broadcasters = filter.broadcasters - key))
	}

	return broadcasterParts + listOfNotNull(
		filter.minMinutes?.let {
			FilterPart(stringResource(R.string.filter_at_least, it), filter.copy(minMinutes = null))
		},
		filter.maxMinutes?.let {
			FilterPart(stringResource(R.string.filter_at_most, it), filter.copy(maxMinutes = null))
		},
		if (filter.onlyWithSubtitles) {
			FilterPart(stringResource(R.string.filter_with_subtitles), filter.copy(onlyWithSubtitles = false))
		} else {
			null
		}
	)
}

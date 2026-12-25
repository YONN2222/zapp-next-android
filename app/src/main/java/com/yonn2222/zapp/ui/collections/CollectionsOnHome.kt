package com.yonn2222.zapp.ui.collections

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.yonn2222.zapp.R
import com.yonn2222.zapp.data.search.MAX_OWN_ROWS
import com.yonn2222.zapp.ui.settings.SettingsHeading
import com.yonn2222.zapp.ui.settings.SwitchRow
import com.yonn2222.zapp.ui.theme.KinoColors
import com.yonn2222.zapp.ui.theme.KinoSpacing
import com.yonn2222.zapp.ui.theme.KinoType
import org.koin.androidx.compose.koinViewModel

/** Which collections are rows of home. They count to the own rows. */
@Composable
fun CollectionsOnHome() {
	val viewModel: CollectionViewModel = koinViewModel()
	val collections by viewModel.collections.collectAsStateWithLifecycle()
	val ownRows by viewModel.ownRows.collectAsStateWithLifecycle()
	val loaded = collections?.takeIf { it.isNotEmpty() } ?: return
	val isFull = ownRows.size >= MAX_OWN_ROWS

	Column {
		SettingsHeading(stringResource(R.string.collections_on_home))
		loaded.forEach { collection ->
			val isShown = ownRows.any { it.collectionId == collection.id }

			SwitchRow(
				title = collection.name,
				isOn = isShown,
				onClick = { viewModel.toggleOnHome(collection) },
				isEnabled = isShown || !isFull
			)
		}
		if (isFull) {
			Text(
				text = stringResource(R.string.own_rows_full),
				modifier = Modifier.padding(horizontal = KinoSpacing.PageMargin, vertical = 8.dp),
				color = KinoColors.TextSecondary,
				style = KinoType.Meta
			)
		}
	}
}

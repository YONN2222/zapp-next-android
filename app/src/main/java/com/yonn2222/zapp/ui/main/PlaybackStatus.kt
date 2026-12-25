package com.yonn2222.zapp.ui.main

import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.yonn2222.zapp.data.catalog.FileMissingException
import com.yonn2222.zapp.ui.components.GlassSurface
import com.yonn2222.zapp.ui.components.playbackErrorText
import com.yonn2222.zapp.ui.download.DownloadPanels
import com.yonn2222.zapp.ui.download.DownloadViewModel
import com.yonn2222.zapp.ui.theme.KinoColors
import com.yonn2222.zapp.ui.theme.KinoShapes
import com.yonn2222.zapp.ui.theme.KinoType
import dev.chrisbanes.haze.HazeState
import kotlinx.coroutines.delay
import org.koin.androidx.compose.koinViewModel
import kotlin.time.Duration.Companion.seconds

private val ERROR_DURATION = 4.seconds

/** Shows that a video is being prepared or why it can not be played. */
@Composable
fun PlaybackStatus(
	viewModel: PlaybackViewModel,
	behind: HazeState,
	modifier: Modifier = Modifier,
	downloadViewModel: DownloadViewModel = koinViewModel()
) {
	val isLoading by viewModel.isLoading.collectAsStateWithLifecycle()
	val error by viewModel.error.collectAsStateWithLifecycle()

	LaunchedEffect(error) {
		val current = error
		if (current is FileMissingException) {
			// its panel offers to load it again or to remove it
			downloadViewModel.manage(current.libraryId)
			viewModel.dismissError()
		} else if (current != null) {
			delay(ERROR_DURATION)
			viewModel.dismissError()
		}
	}

	DownloadPanels(downloadViewModel)

	error?.takeIf { it !is FileMissingException }?.let {
		GlassSurface(behind, KinoShapes.Panel, modifier.padding(24.dp)) {
			Text(
				text = playbackErrorText(it),
				modifier = Modifier
					.widthIn(max = 360.dp)
					.padding(20.dp)
					.semantics { liveRegion = LiveRegionMode.Polite },
				style = KinoType.Button
			)
		}
	}

	if (isLoading) {
		GlassSurface(behind, KinoShapes.Panel, modifier) {
			CircularProgressIndicator(Modifier.padding(20.dp), color = KinoColors.Text)
		}
	}
}

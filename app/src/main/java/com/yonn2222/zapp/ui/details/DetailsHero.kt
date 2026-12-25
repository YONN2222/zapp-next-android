package com.yonn2222.zapp.ui.details

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.yonn2222.zapp.ui.components.BackButton
import com.yonn2222.zapp.ui.components.CatalogImage
import com.yonn2222.zapp.ui.theme.KinoSpacing
import com.yonn2222.zapp.ui.theme.isWideScreen

/** Begins at the upper edge of the screen, behind the status bar. Never cut off at the sides, because broadcasters print the title into their images. */
@Composable
fun DetailsHero(imageUrl: String?, onBackClick: () -> Unit) {
	val window = LocalWindowInfo.current.containerDpSize
	// only wide screens cut something off, at the top and bottom
	val height = minOf(window.width * 9 / 16, if (isWideScreen()) window.height * 0.6f else Dp.Infinity)

	Box {
		Box(
			Modifier
				.fillMaxWidth()
				.height(height)
		) {
			CatalogImage(imageUrl, contentDescription = null, modifier = Modifier.fillMaxSize(), isMainPicture = true)

			Box(
				Modifier
					.fillMaxSize()
					.background(Brush.verticalGradient(0.75f to Color.Transparent, 1f to Color.Black))
			)
		}

		BackButton(
			onBackClick,
			Modifier
				.statusBarsPadding()
				.padding(start = KinoSpacing.PageMargin - 10.dp, top = 8.dp)
		)
	}
}

package com.yonn2222.zapp.ui.television

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.util.lerp
import coil3.compose.AsyncImage

private const val CHANGE_DURATION = 400
private const val SMALL_SCALE = 0.76f

// both keep white text readable on the left half, also on white pictures
private val shadeAtStart = listOf(
	Brush.horizontalGradient(
		0.09f to Color.Black,
		0.26f to Color.Black.copy(alpha = 0.8f),
		0.45f to Color.Black.copy(alpha = 0.62f),
		0.75f to Color.Transparent
	),
	Brush.verticalGradient(
		0.44f to Color.Transparent,
		0.74f to Color.Black.copy(alpha = 0.82f),
		0.96f to Color.Black
	)
)
private val shadeInRows = listOf(
	Brush.horizontalGradient(
		0.24f to Color.Black,
		0.42f to Color.Black.copy(alpha = 0.8f),
		0.56f to Color.Black.copy(alpha = 0.5f),
		0.85f to Color.Transparent
	),
	Brush.verticalGradient(
		0.28f to Color.Transparent,
		0.46f to Color.Black.copy(alpha = 0.4f),
		0.58f to Color.Black
	)
)

/**
 * Picture behind the whole page, without edges.
 *
 * @param startShare 1 fills the screen, 0 only its upper right part, because the rows need the rest
 */
@Composable
fun StagePicture(imageUrl: String?, startShare: () -> Float) {
	Crossfade(
		targetState = imageUrl,
		modifier = Modifier
			.fillMaxSize()
			.drawWithContent {
				drawContent()
				shadeAtStart.forEach { drawRect(it, alpha = startShare()) }
				shadeInRows.forEach { drawRect(it, alpha = 1 - startShare()) }
			}
			.graphicsLayer {
				transformOrigin = TransformOrigin(pivotFractionX = 1f, pivotFractionY = 0f)
				scaleX = lerp(SMALL_SCALE, 1f, startShare())
				scaleY = scaleX
			},
		animationSpec = tween(CHANGE_DURATION)
	) { url ->
		AsyncImage(
			model = url,
			contentDescription = null,
			modifier = Modifier.fillMaxSize(),
			alignment = Alignment.TopCenter,
			contentScale = ContentScale.Crop
		)
	}
}

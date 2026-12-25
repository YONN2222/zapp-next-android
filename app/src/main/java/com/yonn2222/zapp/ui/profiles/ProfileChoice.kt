package com.yonn2222.zapp.ui.profiles

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.lerp
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp
import com.yonn2222.zapp.R
import com.yonn2222.zapp.data.profiles.ProfileStore
import com.yonn2222.zapp.ui.components.allowsMovingContent
import com.yonn2222.zapp.ui.theme.KinoColors
import com.yonn2222.zapp.ui.theme.KinoType
import com.yonn2222.zapp.ui.theme.isTelevision

private val PICTURE_SIZE = 116.dp
private const val GROWN_SCALE = 1.1f

/**
 * "Wer schaut?" on the whole screen. The picture of the chosen profile grows and moves into the header.
 *
 * @param headerPicture its place there, null if the first page has none
 */
@Composable
fun ProfileChoice(profiles: ProfileStore, headerPicture: Rect?, onFinished: () -> Unit) {
	val allProfiles by profiles.profiles.collectAsState()
	val activeId by profiles.activeId.collectAsState()
	val isChoosing by profiles.isChoosing.collectAsState()
	val growth = remember { Animatable(0f) }
	val departure = remember { Animatable(0f) }
	val allowsMovement = allowsMovingContent()
	val lastProfileFocus = remember { FocusRequester() }
	val isTelevision = isTelevision()

	LaunchedEffect(Unit) { if (isTelevision) lastProfileFocus.requestFocus() }
	LaunchedEffect(isChoosing) {
		if (!isChoosing) {
			if (allowsMovement) growth.animateTo(1f, tween(180))
			departure.animateTo(1f, tween(if (allowsMovement) 350 else 200))
			onFinished()
		}
	}

	// keeps touches away from the page below
	BoxWithConstraints(Modifier.fillMaxSize().pointerInput(Unit) {}) {
		val fading = Modifier.graphicsLayer { alpha = 1 - departure.value }

		Box(fading.matchParentSize().background(KinoColors.Background))
		Column(
			modifier = Modifier
				.fillMaxSize()
				.verticalScroll(rememberScrollState())
				.heightIn(min = maxHeight)
				.systemBarsPadding()
				.padding(24.dp),
			horizontalAlignment = Alignment.CenterHorizontally,
			verticalArrangement = Arrangement.spacedBy(36.dp, Alignment.CenterVertically)
		) {
			Text(stringResource(R.string.who_is_watching), fading.semantics { heading() }, style = KinoType.Title)
			FlowRow(
				modifier = Modifier.widthIn(max = 560.dp),
				horizontalArrangement = Arrangement.spacedBy(24.dp, Alignment.CenterHorizontally),
				verticalArrangement = Arrangement.spacedBy(28.dp)
			) {
				allProfiles.forEach { profile ->
					val isActive = profile.id == activeId
					val isPicked = isActive && !isChoosing
					val movesToHeader = isPicked && allowsMovement && headerPicture != null

					ProfileCard(
						profile = profile,
						width = PICTURE_SIZE,
						onClick = { profiles.request(profile.id) },
						modifier = if (isActive) Modifier.focusRequester(lastProfileFocus) else Modifier,
						nameModifier = fading,
						isEnabled = isChoosing
					) {
						ProfilePicture(
							name = profile.picture,
							modifier = when {
								movesToHeader -> Modifier.flight({ growth.value }, { departure.value }, headerPicture)
								isPicked -> fading.flight({ growth.value }, { 0f }, target = null)
								else -> fading
							}.size(PICTURE_SIZE)
						)
					}
				}
			}
		}
	}
}

/** Grows first and then moves from its own place to the target, also with its size. */
@Composable
private fun Modifier.flight(growth: () -> Float, progress: () -> Float, target: Rect?): Modifier {
	var start by remember { mutableStateOf<Rect?>(null) }

	return this
		.onGloballyPositioned { start = it.boundsInRoot() }
		.graphicsLayer {
			val from = start
			val grown = lerp(1f, GROWN_SCALE, growth())
			scaleX = if (from == null || target == null) grown else lerp(grown, target.width / size.width, progress())
			scaleY = scaleX

			if (from != null && target != null) {
				val distance = lerp(Offset.Zero, target.center - from.center, progress())
				translationX = distance.x
				translationY = distance.y
			}
		}
}

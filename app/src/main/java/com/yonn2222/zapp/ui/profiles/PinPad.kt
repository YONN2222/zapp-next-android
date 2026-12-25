package com.yonn2222.zapp.ui.profiles

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.yonn2222.zapp.R
import com.yonn2222.zapp.data.profiles.KidsPin
import com.yonn2222.zapp.data.profiles.PIN_LENGTH
import com.yonn2222.zapp.ui.components.GlassIconButton
import com.yonn2222.zapp.ui.components.clearGlass
import com.yonn2222.zapp.ui.components.kinoClickable
import com.yonn2222.zapp.ui.components.panel.PanelText
import com.yonn2222.zapp.ui.theme.KinoColors
import com.yonn2222.zapp.ui.theme.KinoShapes
import com.yonn2222.zapp.ui.theme.KinoType
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.delay

private val KEY_SIZE = 64.dp

/** Four dots and our own keys, so it also works with a remote control. */
@Composable
private fun PinPad(text: String, onEntered: (String) -> Unit) {
	// not saveable, the PIN must not be written anywhere
	var digits by remember { mutableStateOf("") }
	val enterDigit = { digit: Int ->
		val entered = digits + digit
		digits = if (entered.length == PIN_LENGTH) "" else entered
		if (entered.length == PIN_LENGTH) onEntered(entered)
	}

	Column(
		modifier = Modifier
			.fillMaxWidth()
			.padding(vertical = 8.dp),
		horizontalAlignment = Alignment.CenterHorizontally,
		verticalArrangement = Arrangement.spacedBy(12.dp)
	) {
		Text(text, style = KinoType.Body, textAlign = TextAlign.Center)
		Dots(digits.length)
		(1..9).chunked(3).forEach { line ->
			Row(horizontalArrangement = Arrangement.spacedBy(18.dp)) {
				line.forEach { digit -> DigitKey(digit, enterDigit) }
			}
		}
		Row(horizontalArrangement = Arrangement.spacedBy(18.dp)) {
			Spacer(Modifier.size(KEY_SIZE))
			DigitKey(0, enterDigit)
			GlassIconButton(
				icon = R.drawable.lucide_delete,
				contentDescription = stringResource(R.string.pin_delete_digit),
				onClick = { digits = digits.dropLast(1) },
				size = KEY_SIZE
			)
		}
	}
}

@Composable
private fun Dots(count: Int) {
	val description = stringResource(R.string.pin_digits, count)

	Row(
		modifier = Modifier.semantics { contentDescription = description },
		horizontalArrangement = Arrangement.spacedBy(18.dp)
	) {
		repeat(PIN_LENGTH) { index ->
			Spacer(
				Modifier
					.size(14.dp)
					.background(if (index < count) KinoColors.Text else KinoColors.SelectedChoice, KinoShapes.Capsule)
			)
		}
	}
}

@Composable
private fun DigitKey(digit: Int, onClick: (Int) -> Unit) {
	Box(
		modifier = Modifier
			.size(KEY_SIZE)
			.kinoClickable(KinoShapes.Capsule, onClick = { onClick(digit) })
			.clearGlass(KinoShapes.Capsule),
		contentAlignment = Alignment.Center
	) { Text(digit.toString(), style = KinoType.RowTitle) }
}

/**
 * Asks for the PIN. After too many wrong tries it only shows how long to wait.
 *
 * @param onEntered returns whether it was right
 */
@Composable
fun PinEntry(pin: KidsPin, onEntered: (String) -> Boolean) {
	var isWrong by remember { mutableStateOf(false) }
	var secondsBlocked by remember { mutableIntStateOf(pin.secondsBlocked()) }

	LaunchedEffect(pin) {
		while (true) {
			delay(1.seconds)
			secondsBlocked = pin.secondsBlocked()
		}
	}

	if (!pin.isSet.collectAsState().value) {
		// it got lost, which is the same as forgotten
		PanelText(stringResource(R.string.pin_forgotten))
		return
	}

	if (secondsBlocked > 0) {
		PanelText(stringResource(R.string.pin_blocked, secondsBlocked))
	} else {
		PinPad(stringResource(if (isWrong) R.string.pin_wrong else R.string.pin_needed)) { entered ->
			isWrong = !onEntered(entered)
			secondsBlocked = pin.secondsBlocked()
		}
	}
	PanelText(stringResource(R.string.pin_forgotten), Modifier.padding(top = 8.dp))
}

/** Sets a new PIN, which has to be entered twice. */
@Composable
fun PinCreation(pin: KidsPin, onCreated: () -> Unit) {
	var firstEntry by remember { mutableStateOf<String?>(null) }
	var problem by remember { mutableStateOf<Int?>(null) }

	PinPad(stringResource(if (firstEntry != null) R.string.pin_repeat else problem ?: R.string.pin_create)) { entered ->
		val isSame = firstEntry == entered

		when {
			firstEntry == null -> firstEntry = entered
			isSame && pin.set(entered) -> onCreated()
			else -> {
				firstEntry = null
				problem = if (isSame) R.string.pin_not_saved else R.string.pin_different
			}
		}
	}
}

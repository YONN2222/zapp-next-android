package com.yonn2222.zapp.ui.settings

import android.text.method.LinkMovementMethod
import android.widget.TextView
import androidx.annotation.RawRes
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.res.ResourcesCompat
import com.yonn2222.zapp.BuildConfig
import com.yonn2222.zapp.R
import com.yonn2222.zapp.ui.components.HeaderPage
import com.yonn2222.zapp.ui.television.scrollsWithKeys
import com.yonn2222.zapp.ui.theme.KinoColors
import com.yonn2222.zapp.ui.theme.KinoSpacing
import com.yonn2222.zapp.ui.theme.KinoType
import com.yonn2222.zapp.ui.theme.isTelevision
import com.yonn2222.zapp.util.IntentHelper
import com.yonn2222.zapp.util.IoUtils.readAllText
import io.noties.markwon.Markwon
import org.koin.compose.koinInject

private const val SOURCE_URL = "https://github.com/YONN2222/zapp-next-android"
private const val ORIGINAL_URL = "https://github.com/mediathekview/zapp"
private const val PROJECT_URL = "https://mediathekview.de"

@Composable
fun AboutScreen(
	onChangesClick: () -> Unit,
	onQuestionsClick: () -> Unit,
	onLicencesClick: () -> Unit,
	onBackClick: () -> Unit
) {
	val context = LocalContext.current

	HeaderPage(stringResource(R.string.about), onBackClick) {
		item {
			AboutText()
			SettingRow(
				title = stringResource(R.string.about_changes),
				onClick = onChangesClick,
				detail = "${stringResource(R.string.about_version)} ${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})"
			)
			SettingRow(stringResource(R.string.about_questions), onQuestionsClick)
			SettingRow(stringResource(R.string.about_licences), onLicencesClick)
			SettingRow(
				title = stringResource(R.string.about_source),
				onClick = { IntentHelper.openUrl(context, SOURCE_URL) }
			)
			SettingRow(
				title = stringResource(R.string.about_original),
				onClick = { IntentHelper.openUrl(context, ORIGINAL_URL) },
				detail = stringResource(R.string.about_original_summary)
			)
			SettingRow(
				title = stringResource(R.string.about_project),
				onClick = { IntentHelper.openUrl(context, PROJECT_URL) },
				detail = stringResource(R.string.about_project_summary)
			)
		}
	}
}

@Composable
private fun AboutText() {
	Column(
		modifier = Modifier.padding(horizontal = KinoSpacing.PageMargin, vertical = 12.dp),
		verticalArrangement = Arrangement.spacedBy(8.dp)
	) {
		Text(stringResource(R.string.about_slogan), style = KinoType.RowTitle)
		Text(stringResource(R.string.about_description), style = KinoType.Body)
		Text(stringResource(R.string.about_independent), color = KinoColors.TextSecondary, style = KinoType.Body)
	}
}

/** Long text with headings and links from a markdown file. */
@Composable
fun MarkdownScreen(@StringRes title: Int, @RawRes text: Int, onBackClick: () -> Unit, markwon: Markwon = koinInject()) {
	val listState = rememberLazyListState()
	val isTelevision = isTelevision()

	HeaderPage(stringResource(title), onBackClick, listState = listState) {
		item {
			AndroidView(
				factory = { context ->
					TextView(context).apply {
						typeface = ResourcesCompat.getFont(context, R.font.barlow_regular)
						textSize = 16f
						setLineSpacing(0f, 1.25f)
						setTextColor(KinoColors.Text.toArgb())
						setLinkTextColor(KinoColors.Text.toArgb())
						movementMethod = LinkMovementMethod.getInstance()
						markwon.setMarkdown(this, resources.readAllText(text))
						// the arrows would only jump between the links
						if (isTelevision) isFocusable = false
					}
				},
				modifier = Modifier
					.fillMaxWidth()
					.scrollsWithKeys(listState)
					.padding(horizontal = KinoSpacing.PageMargin, vertical = 12.dp)
			)
		}
	}
}

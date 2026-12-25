package com.yonn2222.zapp.ui.settings

import android.content.Context
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import com.mikepenz.aboutlibraries.entity.Library
import com.mikepenz.aboutlibraries.ui.compose.android.produceLibraries
import com.yonn2222.zapp.R
import com.yonn2222.zapp.ui.components.HeaderPage
import com.yonn2222.zapp.ui.components.panel.GlassPanel
import com.yonn2222.zapp.ui.components.panel.PanelAction
import com.yonn2222.zapp.ui.components.panel.PanelText
import com.yonn2222.zapp.util.IntentHelper
import com.yonn2222.zapp.util.IoUtils.readAllText

/** Something this app is made of. */
private data class Licence(val name: String, val licenceName: String, val text: String, val website: String?)

@Composable
fun LicencesScreen(onBackClick: () -> Unit) {
	val context = LocalContext.current
	val libraries by produceLibraries(R.raw.aboutlibraries)
	val ownLicences = remember(context) { loadOwnLicences(context) }
	val licences = ownLicences + libraries?.libraries.orEmpty().map { it.toLicence() }
	var openLicence by remember { mutableStateOf<Licence?>(null) }

	HeaderPage(stringResource(R.string.about_licences), onBackClick) {
		items(licences) { licence ->
			SettingRow(licence.name, onClick = { openLicence = licence }, detail = licence.licenceName)
		}
	}

	openLicence?.let { licence ->
		GlassPanel(licence.name, onDismiss = { openLicence = null }) {
			licence.website?.let {
				PanelAction(
					text = stringResource(R.string.open_website),
					icon = R.drawable.lucide_external_link,
					onClick = { IntentHelper.openUrl(context, it) }
				)
			}
			PanelText(licence.text)
		}
	}
}

/** The code of the app itself, its font and its icons. */
private fun loadOwnLicences(context: Context) = listOf(
	Licence("Zapp", "MIT", context.readLicence("zapp-mit.txt"), "https://github.com/mediathekview/zapp"),
	Licence("Barlow", "SIL Open Font License 1.1", context.readLicence("barlow-ofl.txt"), "https://tribby.com/barlow"),
	Licence("Lucide", "ISC", context.readLicence("lucide-isc.txt"), "https://lucide.dev")
)

private fun Context.readLicence(fileName: String) = assets.open("licenses/$fileName").use { it.readAllText() }

private fun Library.toLicence() = Licence(
	name = name,
	licenceName = licenses.joinToString { it.name },
	text = licenses.joinToString("\n\n") { it.licenseContent ?: it.name },
	website = website
)

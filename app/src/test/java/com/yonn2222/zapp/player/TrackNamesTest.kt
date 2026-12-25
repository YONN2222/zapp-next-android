package com.yonn2222.zapp.player

import android.app.Application
import androidx.media3.common.C
import androidx.media3.common.Format
import androidx.test.core.app.ApplicationProvider
import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** The labels are those of the broadcasters. */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, qualifiers = "de")
class TrackNamesTest {

	@Test
	fun zdfSoundIsNamedByLanguageAlthoughItDoesNotMarkTheDescription() {
		assertNames(
			listOf("Deutsch", "Englisch", "Deutsch (Audiodeskription)"),
			format("de", "TV Ton"), format("en", "Originalton englisch"), format("de", "Audiodeskription")
		)
	}

	@Test
	fun arteSoundDoesNotRepeatItsLanguage() {
		assertNames(
			listOf("Deutsch", "Deutsch (Klare Sprache)", "Französisch (Audiodeskription)", "Englisch", "Mehrsprachig", "stumm"),
			format("de", "Deutsch"),
			format("de", "Deutsch (Klare Sprache)"),
			format("fr", "Französisch (Audiodeskription)", C.ROLE_FLAG_DESCRIBES_VIDEO),
			format("en", "Englisch (Original)"),
			format("mul", "Mehrsprachig"),
			format("und", "stumm (Original)")
		)
	}

	@Test
	fun arteCodesBecomeNames() {
		assertNames(
			listOf("Deutsch", "Französisch", "Englisch", "Deutsch (für Hörgeschädigte)", "Originalversion"),
			format("de", "VA-ALL"), format(null, "VF-STF"), format("en", "VO (Forced)"), format("de", "VA-STMA"), format("und", "VO")
		)
	}

	@Test
	fun subtitlesSayWhoTheyAreFor() {
		assertNames(
			listOf("Deutsch", "Deutsch (für Hörgeschädigte)", "Polnisch (für Hörgeschädigte)"),
			format("de", "Deutsch"),
			format("de", "Deutsch (Für Gehörlose und Schwerhörige)"),
			format("pl", null, C.ROLE_FLAG_DESCRIBES_MUSIC_AND_SOUND)
		)
	}

	@Test
	fun tracksThatLookTheSameGetWhatTellsThemApart() {
		assertNames(
			listOf("Deutsch (Audiodeskription, Stereo)", "Deutsch (Audiodeskription, 5.1)"),
			format("de", "Audiodeskription", channels = 2), format("de", "Audiodeskription", channels = 6)
		)
		assertNames(
			listOf("Deutsch (TV Ton)", "Deutsch (Kinoton)"),
			format("de", "TV Ton"), format("de", "Kinoton")
		)
		assertNames(listOf("Deutsch", "Deutsch (2)"), format("de", "Deutsch"), format("de", "VA-ALL"))
	}

	@Test
	fun theSameTrackTwiceHasTheSameName() {
		assertNames(
			listOf("Deutsch (Audiodeskription)", "Deutsch (Audiodeskription)"),
			format("de", "Audiodeskription"), format("de", "Audiodeskription")
		)
	}

	@Test
	fun unknownTracksKeepTheirName() {
		assertNames(listOf("Originalton", "fallback"), format("mis", "Originalton"), format(null, null))
	}

	private fun assertNames(expected: List<String>, vararg formats: Format) {
		val resources = ApplicationProvider.getApplicationContext<Application>().resources
		assertEquals(expected, trackNames(formats.toList(), resources, Locale.GERMAN) { "fallback" })
	}

	private fun format(language: String?, label: String?, roles: Int = 0, channels: Int = Format.NO_VALUE): Format =
		Format.Builder().setLanguage(language).setLabel(label).setRoleFlags(roles).setChannelCount(channels).build()
}

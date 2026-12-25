package com.yonn2222.zapp.ui.backup

import android.app.Application
import android.net.Uri
import android.os.Looper
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.yonn2222.zapp.R
import com.yonn2222.zapp.data.backup.BackupRepository
import com.yonn2222.zapp.data.backup.backupText
import com.yonn2222.zapp.data.library.ZappDatabase
import com.yonn2222.zapp.data.profiles.ActiveProfile
import com.yonn2222.zapp.data.profiles.KidsPin
import com.yonn2222.zapp.data.profiles.ProfileStore
import com.yonn2222.zapp.data.settings.AppSettings
import java.io.File
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class)
class BackupViewModelTest {

	private val context = ApplicationProvider.getApplicationContext<Application>()
	private val database = Room.inMemoryDatabaseBuilder(context, ZappDatabase::class.java).build()
	private val activeProfile = ActiveProfile(context)
	private val settings = AppSettings(context, activeProfile)
	private val profiles = ProfileStore(activeProfile, settings, KidsPin(context)) {}
	private val viewModel =
		BackupViewModel(BackupRepository(context, database, profiles, settings), context.contentResolver)
	private val file = File(context.cacheDir, "Zapp.json")

	@After
	fun tearDown() = database.close()

	@Test
	fun savedFileReplacesTheOldOneAndCanBeReadAgain() {
		file.writeText("x".repeat(100_000))

		viewModel.save(Uri.fromFile(file), profileId = null)
		waitUntil { file.length() in 1 until 100_000 && file.readText().endsWith("}") }
		viewModel.read(Uri.fromFile(file))
		waitUntil { viewModel.panel.value != null }

		val question = viewModel.panel.value as BackupPanel.Question
		assertEquals(profiles.profiles.value, question.changes.map { it.target })
	}

	@Test
	fun newKidsProfileAsksForAPinAndIsLoadedAfterwards() {
		file.writeText(backupText())
		viewModel.read(Uri.fromFile(file))
		waitUntil { viewModel.panel.value is BackupPanel.Question }

		viewModel.import(viewModel.panel.value as BackupPanel.Question)
		waitUntil { viewModel.panel.value is BackupPanel.NewPin }
		assertEquals(1, profiles.profiles.value.size)

		profiles.kidsPin.set("4711")
		viewModel.import((viewModel.panel.value as BackupPanel.NewPin).question)
		waitUntil { viewModel.panel.value is BackupPanel.Message }
		assertEquals(R.string.backup_loaded, (viewModel.panel.value as BackupPanel.Message).text)
		assertEquals(3, profiles.profiles.value.size)
	}

	@Test
	fun twoFastTapsAddTheProfilesOnce() {
		profiles.kidsPin.set("4711")
		file.writeText(backupText())
		viewModel.read(Uri.fromFile(file))
		waitUntil { viewModel.panel.value is BackupPanel.Question }

		val question = viewModel.panel.value as BackupPanel.Question
		repeat(2) { viewModel.import(question) }

		waitUntil { viewModel.panel.value is BackupPanel.Message }
		assertEquals(3, profiles.profiles.value.size)
	}

	@Test
	fun fileThatIsTooLargeOnlyLeadsToAMessage() {
		file.bufferedWriter().use { writer ->
			writer.write("{\"format\": \"")
			val part = "x".repeat(1_000_000)
			repeat(101) { writer.write(part) }
			writer.write("\"}")
		}

		viewModel.read(Uri.fromFile(file))

		waitUntil { viewModel.panel.value != null }
		assertEquals(R.string.backup_broken, (viewModel.panel.value as BackupPanel.Message).text)
	}

	@Test
	fun filesThatCanNotBeUsedOnlyLeadToAMessage() {
		file.writeText("no backup")
		viewModel.read(Uri.fromFile(file))
		waitUntil { viewModel.panel.value != null }
		assertEquals(R.string.backup_broken, (viewModel.panel.value as BackupPanel.Message).text)

		viewModel.close()
		viewModel.save(Uri.fromFile(File(context.cacheDir, "missing/Zapp.json")), profileId = null)
		waitUntil { viewModel.panel.value != null }
		assertEquals(R.string.backup_not_saved, (viewModel.panel.value as BackupPanel.Message).text)
	}

	private fun waitUntil(condition: () -> Boolean) {
		val end = System.currentTimeMillis() + 60_000
		while (!condition() && System.currentTimeMillis() < end) {
			shadowOf(Looper.getMainLooper()).idle()
			Thread.sleep(20)
		}
		assertTrue(condition())
	}
}

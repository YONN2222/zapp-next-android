package com.yonn2222.zapp.ui.backup

import android.content.ContentResolver
import android.net.Uri
import androidx.annotation.StringRes
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.yonn2222.zapp.R
import com.yonn2222.zapp.data.backup.BackupChange
import com.yonn2222.zapp.data.backup.BackupFile
import com.yonn2222.zapp.data.backup.BackupRepository
import com.yonn2222.zapp.data.backup.BrokenBackupException
import com.yonn2222.zapp.data.backup.NewerBackupException
import com.yonn2222.zapp.data.backup.PinMissingException
import com.yonn2222.zapp.data.backup.TooManyProfilesException
import com.yonn2222.zapp.data.backup.readBackup
import com.yonn2222.zapp.data.backup.writeTo
import java.io.IOException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okio.Buffer
import okio.ForwardingSource
import okio.Source
import okio.buffer
import okio.source
import timber.log.Timber

/** 20,000 entries of the history with 20,000 different videos are 70 MB. */
private const val MAX_FILE_BYTES = 100_000_000L

sealed interface BackupPanel {

	/** What the [file] would add. */
	class Question(val file: BackupFile, val changes: List<BackupChange>) : BackupPanel

	/** Nobody gets a kids profile that can be left without a PIN. */
	class NewPin(val question: Question) : BackupPanel

	class Message(@StringRes val text: Int) : BackupPanel
}

private class LimitedSource(file: Source) : ForwardingSource(file) {
	private var bytesRead = 0L

	override fun read(sink: Buffer, byteCount: Long): Long {
		if (bytesRead > MAX_FILE_BYTES) throw IOException("The file is too large.")
		return super.read(sink, byteCount).also { bytesRead += it }
	}
}

class BackupViewModel(private val repository: BackupRepository, private val files: ContentResolver) : ViewModel() {

	private val _panel = MutableStateFlow<BackupPanel?>(null)

	/** Null if none is open. */
	val panel: StateFlow<BackupPanel?> = _panel

	fun close() {
		_panel.value = null
	}

	fun showMessage(@StringRes text: Int) {
		_panel.value = BackupPanel.Message(text)
	}

	/** @param profileId null for all profiles */
	fun save(uri: Uri, profileId: String?) = attempt(R.string.backup_not_saved) {
		val backup = repository.create(profileId)

		withContext(Dispatchers.IO) {
			val output = files.openOutputStream(uri, "wt") ?: throw IOException("The file can not be opened.")
			output.bufferedWriter().use { backup.writeTo(it) }
		}
	}

	fun read(uri: Uri) = attempt(R.string.backup_broken) {
		val file = withContext(Dispatchers.IO) { readFile(uri) }
		_panel.value = BackupPanel.Question(file, repository.findChanges(file))
	}

	fun import(question: BackupPanel.Question) {
		// two fast taps would add the profiles twice
		if (_panel.value == null) return
		close()

		attempt(R.string.backup_broken) {
			try {
				repository.import(question.file, question.changes)
				showMessage(R.string.backup_loaded)
			} catch (_: PinMissingException) {
				_panel.value = BackupPanel.NewPin(question)
			}
		}
	}

	private fun readFile(uri: Uri): BackupFile {
		val input = files.openInputStream(uri) ?: throw IOException("The file can not be opened.")

		return LimitedSource(input.source()).buffer().use { source ->
			// somebody can also pick a video
			if (!source.request(1) || source.buffer[0] != '{'.code.toByte()) throw BrokenBackupException()
			readBackup(source.inputStream().reader())
		}
	}

	/** Files belong to other apps, so anything can go wrong with them. */
	private fun attempt(@StringRes failureText: Int, action: suspend () -> Unit) {
		viewModelScope.launch {
			try {
				action()
			} catch (e: CancellationException) {
				throw e
			} catch (e: OutOfMemoryError) {
				// old devices give an app little, and nothing has been changed yet
				Timber.w(e, "backup too large")
				showMessage(failureText)
			} catch (e: Exception) {
				Timber.w(e, "backup failed")
				showMessage(
					when (e) {
						is NewerBackupException -> R.string.backup_newer
						is TooManyProfilesException -> R.string.backup_too_many_profiles
						else -> failureText
					}
				)
			}
		}
	}
}

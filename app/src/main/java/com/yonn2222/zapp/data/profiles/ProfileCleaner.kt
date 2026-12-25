package com.yonn2222.zapp.data.profiles

import android.content.Context
import androidx.core.content.edit
import androidx.preference.PreferenceManager
import com.yonn2222.zapp.data.library.ZappDatabase
import com.yonn2222.zapp.data.reminders.ReminderAlarms
import com.yonn2222.zapp.data.settings.AppSettings
import com.yonn2222.zapp.data.sync.SyncState
import com.yonn2222.zapp.download.DownloadController
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

private const val DELETED_PROFILES = "deleted_profiles"

/**
 * Deletes what a profile has left behind: at once, and again at the next start, because the player,
 * a download or a check that was still running can write something for it afterwards.
 */
class ProfileCleaner(
	context: Context,
	private val scope: CoroutineScope,
	private val activeProfile: ActiveProfile,
	private val settings: AppSettings,
	private val database: ZappDatabase,
	private val reminderAlarms: ReminderAlarms,
	private val downloadController: DownloadController,
	private val syncState: SyncState
) {

	private val preferences = PreferenceManager.getDefaultSharedPreferences(context)

	private val waitingIds: Set<String>
		get() = preferences.getStringSet(DELETED_PROFILES, null).orEmpty()

	/** @param profileId of a profile that is not part of the list any more */
	fun delete(profileId: String) {
		syncState.noteDeletedProfile(profileId)
		preferences.edit(commit = true) { putStringSet(DELETED_PROFILES, waitingIds + profileId) }
		scope.launch { clean(profileId) }
	}

	/** Call this when the app starts. */
	fun finishDeletions() {
		scope.launch {
			waitingIds.forEach { profileId ->
				clean(profileId)
				preferences.edit { putStringSet(DELETED_PROFILES, waitingIds - profileId) }
			}
		}
	}

	private suspend fun clean(profileId: String) {
		settings.of(profileId).reminders.value.value.forEach { reminderAlarms.cancel(it, profileId) }
		downloadController.deleteAllOf(profileId)
		database.profileDao().deleteProfile(profileId)
		activeProfile.deletePreferences(profileId)
		settings.expiryNotices.set(settings.expiryNotices.value.value - profileId)
	}
}
